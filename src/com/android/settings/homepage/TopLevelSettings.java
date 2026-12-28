/*
 * Copyright (C) 2018 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.homepage;

import static com.android.settings.search.actionbar.SearchMenuController.NEED_SEARCH_ICON_IN_ACTION_BAR;
import static com.android.settingslib.search.SearchIndexable.MOBILE;

import android.app.Activity;
import android.app.Application;
import android.app.settings.SettingsEnums;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.SearchIndexableResource;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;
import androidx.recyclerview.widget.RecyclerView;
import androidx.window.embedding.ActivityEmbeddingController;

import com.android.settings.R;
import com.android.settings.SettingsActivity;
import com.android.settings.activityembedding.ActivityEmbeddingRulesController;
import com.android.settings.activityembedding.ActivityEmbeddingUtils;
import com.android.settings.core.RoundCornerPreferenceAdapter;
import com.android.settings.core.SubSettingLauncher;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.overlay.FeatureFactory;
import com.android.settings.overlay.SupportFeatureProvider;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settings.support.SupportPreferenceController;
import com.android.settings.utils.ContextUtilsKt;
import com.android.settings.utils.DesktopSettingsUtils;
import com.android.settings.widget.HomepagePreference;
import com.android.settings.widget.HomepagePreferenceLayoutHelper.HomepagePreferenceLayout;
import com.android.settingslib.core.instrumentation.Instrumentable;
import com.android.settingslib.drawer.Tile;
import com.android.settingslib.search.SearchIndexable;
import com.android.settingslib.widget.SettingsThemeHelper;

import java.util.List;

@SearchIndexable(forTarget = MOBILE)
public class TopLevelSettings extends DashboardFragment implements SplitLayoutListener,
        PreferenceFragmentCompat.OnPreferenceStartFragmentCallback {

    private static final String TAG = "TopLevelSettings";
    private static final String SAVED_HIGHLIGHT_MIXIN = "highlight_mixin";

    @VisibleForTesting
    static final String PREF_KEY_SUPPORT = "top_level_support";
    private static final String GRID_CONTROL_AUTHORITY_SUFFIX = ".grid_control";
    private static final String ICON_THEMED_PATH = "icon_themed";
    private static final String COL_BOOLEAN_VALUE = "boolean_value";

    private boolean mIsEmbeddingActivityEnabled;
    private TopLevelHighlightMixin mHighlightMixin;
    private int mPaddingHorizontal;
    private boolean mScrollNeeded = true;
    private boolean mFirstStarted = true;
    private ActivityEmbeddingController mActivityEmbeddingController;

    @Nullable
    private Activity mCurrentSecondaryPaneActivity;

    private final Application.ActivityLifecycleCallbacks mActivityLifecycleCallbacks =
            new Application.ActivityLifecycleCallbacks() {
                @Override
                public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                    if (activity == getActivity() || activity == null) {
                        return;
                    }

                    // In a multi-window environment, multiple Settings instances can exist.
                    // We only want to track secondary pane activities that belong to the same
                    // task (taskId) as this TopLevelSettings fragment, avoiding cross-talk.
                    if (activity.getTaskId() == getActivity().getTaskId()) {
                        mCurrentSecondaryPaneActivity = activity;
                    }
                }

                @Override
                public void onActivityStarted(Activity activity) {}

                @Override
                public void onActivityResumed(Activity activity) {}

                @Override
                public void onActivityPaused(Activity activity) {}

                @Override
                public void onActivityStopped(Activity activity) {}

                @Override
                public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}

                @Override
                public void onActivityDestroyed(Activity activity) {
                    if (mCurrentSecondaryPaneActivity == activity) {
                        mCurrentSecondaryPaneActivity = null;
                    }
                }
            };

    public TopLevelSettings() {
        final Bundle args = new Bundle();
        // Disable the search icon because this page uses a full search view in actionbar.
        args.putBoolean(NEED_SEARCH_ICON_IN_ACTION_BAR, false);
        setArguments(args);
    }

    /** Dependency injection ctor only for testing. */
    @VisibleForTesting
    public TopLevelSettings(TopLevelHighlightMixin highlightMixin) {
        this();
        mHighlightMixin = highlightMixin;
    }

    @Override
    protected int getPreferenceScreenResId() {
        return getPreferenceLayoutResId(getContext());
    }

    @Override
    protected String getLogTag() {
        return TAG;
    }

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.DASHBOARD_SUMMARY;
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        HighlightableMenu.fromXml(context, getPreferenceScreenResId());
        use(SupportPreferenceController.class).setActivity(getActivity());

        // We register the lifecycle callback here in onAttach() rather than onCreate()
        // to securely grab the application context before any early returns. Unregistering
        // in onDetach() (instead of onDestroy()) ensures complete cleanup, avoiding a known
        // issue where getActivity() might return null if the fragment is already detached
        // during fragment destruction.
        if (ActivityEmbeddingUtils.isSearchInPrimaryPaneEnabled(context)) {
            Context appContext = context.getApplicationContext();
            if (appContext instanceof Application) {
                ((Application) appContext)
                        .registerActivityLifecycleCallbacks(mActivityLifecycleCallbacks);
            }
        }
    }

    @Override
    public void onDetach() {
        super.onDetach();
        if (ActivityEmbeddingUtils.isSearchInPrimaryPaneEnabled(getContext())) {
            Context appContext = getContext().getApplicationContext();
            if (appContext instanceof Application) {
                ((Application) appContext)
                        .unregisterActivityLifecycleCallbacks(mActivityLifecycleCallbacks);
            }
        }
    }

    @Override
    public int getHelpResource() {
        // Disable the help icon because this page uses a full search view in actionbar.
        return 0;
    }

    @Override
    public Fragment getCallbackFragment() {
        return this;
    }

    @Override
    public boolean onPreferenceTreeClick(Preference preference) {
        if (isDuplicateClick(preference)) {
            return true;
        }

        // Register SplitPairRule for SubSettings.
        ActivityEmbeddingRulesController.registerSubSettingsPairRule(getContext(),
                true /* clearTop */);

        setHighlightPreferenceKey(preference.getKey());
        return super.onPreferenceTreeClick(preference);
    }

    @Override
    public boolean onPreferenceStartFragment(PreferenceFragmentCompat caller, Preference pref) {
        new SubSettingLauncher(getActivity())
                .setDestination(pref.getFragment())
                .setArguments(pref.getExtras())
                .setSourceMetricsCategory(caller instanceof Instrumentable
                        ? ((Instrumentable) caller).getMetricsCategory()
                        : Instrumentable.METRICS_CATEGORY_UNKNOWN)
                .setTitleRes(-1)
                .setIsSecondLayerPage(true)
                .launch();
        return true;
    }

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);
        mIsEmbeddingActivityEnabled =
                ActivityEmbeddingUtils.isEmbeddingActivityEnabled(getContext());
        if (!mIsEmbeddingActivityEnabled) {
            return;
        }

        if (icicle != null) {
            mHighlightMixin = icicle.getParcelable(SAVED_HIGHLIGHT_MIXIN);
            if (mHighlightMixin != null) {
                mScrollNeeded = !mHighlightMixin.isActivityEmbedded() && isActivityEmbedded();
            }
        }
        if (mHighlightMixin == null) {
            mHighlightMixin = new TopLevelHighlightMixin();
        }
    }

    /** Wrap ActivityEmbeddingController#isActivityEmbedded for testing. */
    @VisibleForTesting
    public boolean isActivityEmbedded() {
        if (mActivityEmbeddingController == null) {
            mActivityEmbeddingController = ActivityEmbeddingController.getInstance(getActivity());
        }
        return mActivityEmbeddingController.isActivityEmbedded(getActivity());
    }

    @Override
    public void onStart() {
        if (mFirstStarted) {
            mFirstStarted = false;
            FeatureFactory.getFeatureFactory().getSearchFeatureProvider().sendPreIndexIntent(
                    getContext());
        }
        super.onStart();
    }

    void setDefaultHighlightIfNeeded() {
        if (isOnlyOneActivityInTask() && !isActivityEmbedded()) {
            // Set default highlight menu key for 1-pane homepage since it will show the placeholder
            // page once changing back to 2-pane.
            Log.i(TAG, "Set default menu key");
            setHighlightMenuKey(getString(SettingsHomepageActivity.DEFAULT_HIGHLIGHT_MENU_KEY),
                    /* scrollNeeded= */ false);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshHomepageIconTint();
    }

    /* FundamentalOS: when ThemePicker's "themed icons" toggle is on, tint the top-level
       homepage icons with the Monet secondary-container colors; otherwise keep the stock
       per-category colored icons. */
    private void refreshHomepageIconTint() {
        final Context context = getContext();
        if (context == null || !SettingsThemeHelper.isExpressiveTheme(context)) {
            return;
        }
        final boolean themed = isThemedIconsEnabled(context);
        iteratePreferences(preference -> {
            final int resId = homepageIconRes(preference.getKey());
            if (resId == 0) {
                return;
            }
            // Re-inflate a fresh copy each time so turning themed icons off restores
            // the stock per-category color. These icons can not be copied via
            // getConstantState() -- their glyph layer is a TintDrawable whose
            // constant state is null -- so we always start from the resource.
            preference.setIcon(themed
                    ? buildMonetIcon(context, resId)
                    : context.getDrawable(resId));
        });
    }

    private static Drawable buildMonetIcon(Context context, int resId) {
        final Drawable icon = context.getDrawable(resId);
        if (!(icon instanceof LayerDrawable)) {
            return icon;
        }
        final LayerDrawable layers = (LayerDrawable) icon.mutate();
        final int count = layers.getNumberOfLayers();
        if (count < 2) {
            return layers;
        }
        // The stock per-category hue is baked into the background chip
        // (an AdaptiveIconShapeDrawable == ShapeDrawable, android:color=...).
        final Drawable chip = layers.getDrawable(0);
        int designColor = 0;
        if (chip instanceof ShapeDrawable) {
            designColor = ((ShapeDrawable) chip).getPaint().getColor();
        }
        if (android.graphics.Color.alpha(designColor) == 0) {
            designColor = context.getColor(com.android.settingslib.widget.theme.R.color
                    .settingslib_materialColorSecondaryContainer);
        }
        final int[] pair = HomepageIconColors.harmonizedContainer(context, designColor);
        // Layer 0 = background chip (container), top layer = glyph (on-container).
        layers.getDrawable(0).setTintList(ColorStateList.valueOf(pair[0]));
        layers.getDrawable(count - 1).setTintList(ColorStateList.valueOf(pair[1]));
        return layers;
    }


    /** Maps a top-level homepage preference key to its ic_homepage_* drawable, or 0. */
    private static int homepageIconRes(String key) {
        if (key == null) {
            return 0;
        }
        switch (key) {
            case "top_level_network": return R.drawable.ic_homepage_network;
            case "top_level_connected_devices": return R.drawable.ic_homepage_connected_device;
            case "top_level_apps": return R.drawable.ic_homepage_apps;
            case "top_level_notifications": return R.drawable.ic_homepage_notification;
            case "top_level_sound": return R.drawable.ic_homepage_sound;
            case "top_level_priority_modes": return R.drawable.ic_homepage_modes;
            case "top_level_communal": return R.drawable.ic_homepage_hub_mode;
            case "top_level_display": return R.drawable.ic_homepage_display;
            case "top_level_wallpaper": return R.drawable.ic_homepage_wallpaper;
            case "top_level_storage": return R.drawable.ic_homepage_storage;
            case "top_level_battery": return R.drawable.ic_homepage_battery;
            case "top_level_system": return R.drawable.ic_homepage_system_dashboard;
            case "top_level_about_device": return R.drawable.ic_homepage_about;
            case "top_level_safety_center": return R.drawable.ic_homepage_safety_center;
            case "top_level_security": return R.drawable.ic_homepage_security;
            case "top_level_privacy": return R.drawable.ic_homepage_privacy;
            case "top_level_location": return R.drawable.ic_homepage_location;
            case "top_level_accounts": return R.drawable.ic_homepage_accounts;
            case "top_level_accounts_and_backup":
                return R.drawable.ic_homepage_accounts_and_backup;
            case "top_level_supervision": return R.drawable.ic_homepage_supervision;
            case "top_level_emergency": return R.drawable.ic_homepage_emergency;
            case "top_level_accessibility": return R.drawable.ic_homepage_accessibility;
            case "top_level_support": return R.drawable.ic_homepage_support;
            default: return 0;
        }
    }

    private static boolean isThemedIconsEnabled(Context context) {
        try {
            final Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            final ResolveInfo info = context.getPackageManager()
                    .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            if (info == null || info.activityInfo == null) {
                return false;
            }
            final Uri uri = new Uri.Builder().scheme("content")
                    .authority(info.activityInfo.packageName + GRID_CONTROL_AUTHORITY_SUFFIX)
                    .appendPath(ICON_THEMED_PATH).build();
            try (Cursor cursor =
                    context.getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    final int index = cursor.getColumnIndex(COL_BOOLEAN_VALUE);
                    return index >= 0 && cursor.getInt(index) == 1;
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Unable to read themed-icons state from launcher", e);
        }
        return false;
    }

    private boolean isOnlyOneActivityInTask() {
        return ContextUtilsKt.isOnlyOneActivityInTask(getContext());
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mHighlightMixin != null) {
            mHighlightMixin.setActivityEmbedded(isActivityEmbedded());
            outState.putParcelable(SAVED_HIGHLIGHT_MIXIN, mHighlightMixin);
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        highlightPreferenceIfNeeded();
    }

    @Override
    public void onSplitLayoutChanged(boolean isRegularLayout) {
        iteratePreferences(preference -> {
            if (preference instanceof HomepagePreferenceLayout) {
                ((HomepagePreferenceLayout) preference).getHelper().setIconVisible(isRegularLayout);
            }
        });
    }

    @Override
    public void highlightPreferenceIfNeeded() {
        if (mHighlightMixin != null) {
            mHighlightMixin.highlightPreferenceIfNeeded();
        }
    }

    @Override
    public RecyclerView onCreateRecyclerView(LayoutInflater inflater, ViewGroup parent,
            Bundle savedInstanceState) {
        RecyclerView recyclerView = super.onCreateRecyclerView(inflater, parent,
                savedInstanceState);
        recyclerView.setVerticalScrollBarEnabled(false);
        recyclerView.setHorizontalScrollBarEnabled(false);

        recyclerView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                setPaddingHorizontal(mPaddingHorizontal);
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
            }
        });
        return recyclerView;
    }

    /** Sets the horizontal padding */
    public void setPaddingHorizontal(int padding) {
        mPaddingHorizontal = padding;
        RecyclerView recyclerView = getListView();
        if (recyclerView != null) {
            int paddingBottom = 0;
            if (isRunningInFreeformWindow(recyclerView)) {
                paddingBottom = getResources().getDimensionPixelSize(
                    R.dimen.dashboard_padding_bottom);
            }
            recyclerView.setPadding(padding, 0, padding, paddingBottom);
        }
    }

    /**
     * Returns true if the view is running in a freeform window.
     */
    @VisibleForTesting
    boolean isRunningInFreeformWindow(View view) {
        WindowInsets insets = view.getRootWindowInsets();
        if (insets != null) {
            return insets.isVisible(WindowInsets.Type.captionBar());
        }
        return false;
    }

    /** Returns a {@link TopLevelHighlightMixin} that performs highlighting */
    public TopLevelHighlightMixin getHighlightMixin() {
        return mHighlightMixin;
    }

    /** Highlight a preference with specified preference key */
    public void setHighlightPreferenceKey(@Nullable String prefKey) {
        SupportFeatureProvider supportFeatureProvider =
                FeatureFactory.getFeatureFactory().getSupportFeatureProvider();
        if (mHighlightMixin != null) {
            // Skip Support unless it is two-pane.
            boolean shouldClearHighlight = TextUtils.equals(prefKey, PREF_KEY_SUPPORT)
                    && (supportFeatureProvider == null
                            || !supportFeatureProvider.isSupportTwoPane(getContext()));

            mHighlightMixin.setHighlightPreferenceKey(shouldClearHighlight ? null : prefKey);
        }
    }

    /** Returns whether clicking the specified preference is considered as a duplicate click. */
    public boolean isDuplicateClick(Preference pref) {
        /*
         * A click is considered a "duplicate" and will be ignored (returning true) IF:
         * 1. The device supports Activity Embedding (two-pane layout), AND
         * 2. The newly clicked preference is already the globally marked
         *    highlighted preference, AND
         * 3. The current activity is currently embedded, AND
         * 4. (If the search in primary pane flag is enabled) The secondary pane is actively
         *    displaying the exact Fragment or Intent targeted by this preference. If the user
         *    navigated deeper into the secondary pane (e.g. from an L2 page to an L3 page), this
         *    returns false so the click is treated as a new action that relaunches the base L2
         *    page.
         */
        boolean isAlreadyHighlighted = mHighlightMixin != null
                && TextUtils.equals(pref.getKey(), mHighlightMixin.getHighlightPreferenceKey())
                && isActivityEmbedded();

        if (isAlreadyHighlighted
                && ActivityEmbeddingUtils.isSearchInPrimaryPaneEnabled(getContext())) {
            return isSecondaryPaneCurrent(pref);
        }

        return isAlreadyHighlighted;
    }

    /**
     * Returns whether the secondary pane is currently showing the page that the preference would
     * launch.
     */
    @VisibleForTesting
    public boolean isSecondaryPaneCurrent(Preference pref) {
        // Liveness check: if there is no secondary pane, it isn't "current"
        if (mCurrentSecondaryPaneActivity == null || mCurrentSecondaryPaneActivity.isFinishing()
                || mCurrentSecondaryPaneActivity.isDestroyed()) {
            return false;
        }

        Intent secondaryPaneIntent = mCurrentSecondaryPaneActivity.getIntent();
        if (secondaryPaneIntent == null) {
            return false;
        }

        // Internal Settings pages are defined as Fragments. When launched, the Fragment class name
        // is wrapped inside a SubSettings Intent as an extra. Thus, to determine if the
        // secondary pane is displaying the user's clicked preference, we check if the fragment
        // names match.
        if (pref.getFragment() != null) {
            if (secondaryPaneIntent.hasExtra(SettingsActivity.EXTRA_SHOW_FRAGMENT)) {
                return TextUtils.equals(pref.getFragment(),
                        secondaryPaneIntent.getStringExtra(SettingsActivity.EXTRA_SHOW_FRAGMENT));
            }
            return false;
        }

        // External or special Settings pages are defined as explicit Intents rather than Fragments.
        // For these, we rigorously compare the clicked intent against the secondary pane's Intent.
        if (pref.getIntent() != null) {
            return pref.getIntent().filterEquals(secondaryPaneIntent);
        }

        return false;
    }

    /** Show/hide the highlight on the menu entry for the search page presence */
    public void setMenuHighlightShowed(boolean show) {
        if (mHighlightMixin != null) {
            mHighlightMixin.setMenuHighlightShowed(show);
        }
    }

    /** Highlight and scroll to a preference with specified menu key */
    public void setHighlightMenuKey(String menuKey, boolean scrollNeeded) {
        if (mHighlightMixin != null) {
            mHighlightMixin.setHighlightMenuKey(menuKey, scrollNeeded);
        }
    }

    @Override
    protected boolean shouldForceRoundedIcon() {
        return getContext().getResources()
                .getBoolean(R.bool.config_force_rounded_icon_TopLevelSettings);
    }

    @Override
    protected RecyclerView.Adapter onCreateAdapter(PreferenceScreen preferenceScreen) {
        if (mIsEmbeddingActivityEnabled && (getActivity() instanceof SettingsHomepageActivity)) {
            return mHighlightMixin.onCreateAdapter(this, preferenceScreen, mScrollNeeded);
        }

        return new RoundCornerPreferenceAdapter(preferenceScreen);
    }

    @Override
    protected Preference createPreference(Tile tile) {
        return new HomepagePreference(getPrefContext());
    }

    void reloadHighlightMenuKey() {
        if (mHighlightMixin != null) {
            mHighlightMixin.reloadHighlightMenuKey(getArguments());
        }
    }

    private void iteratePreferences(PreferenceJob job) {
        if (job == null || getPreferenceManager() == null) {
            return;
        }
        PreferenceScreen screen = getPreferenceScreen();
        if (screen == null) {
            return;
        }

        job.init();
        iteratePreferences(screen, job);
    }

    private void iteratePreferences(PreferenceGroup group, PreferenceJob job) {
        int count = group.getPreferenceCount();
        for (int i = 0; i < count; i++) {
            Preference preference = group.getPreference(i);
            job.doForEach(preference);
            if (preference instanceof PreferenceCategory) {
                iteratePreferences((PreferenceCategory) preference, job);
            }
        }
    }

    private interface PreferenceJob {
        default void init() {
        }

        void doForEach(Preference preference);
    }

    private static int getPreferenceLayoutResId(Context context) {
        if (DesktopSettingsUtils.shouldShowTopLevelDeviceCategory(context)) {
            return R.xml.top_level_settings_expressive_desktop;
        }

        return SettingsThemeHelper.isExpressiveTheme(context)
                ? R.xml.top_level_settings_expressive
                : R.xml.top_level_settings;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider() {

                @Override
                @NonNull
                public List<SearchIndexableResource> getXmlResourcesToIndex(
                        @NonNull Context context, boolean enabled) {
                    SearchIndexableResource sir = new SearchIndexableResource(context);
                    sir.xmlResId = getPreferenceLayoutResId(context);
                    return List.of(sir);
                }

                @Override
                protected boolean isPageSearchEnabled(Context context) {
                    // Never searchable, all entries in this page are already indexed elsewhere.
                    return false;
                }
            };
}
