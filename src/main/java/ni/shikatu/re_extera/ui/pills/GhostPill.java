package ni.shikatu.re_extera.ui.pills;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import com.exteragram.messenger.pillstack.ui.PillStackPreferencesActivity;
import com.exteragram.messenger.pillstack.ui.pills.BasePill;
import ni.shikatu.re_extera.localization.Localization;
import ni.shikatu.re_extera.settings.Settings;
import ni.shikatu.re_extera.settings.newui.GhostFragment;
import ni.shikatu.re_extera.utils.GhostMenuHelper;
import ni.shikatu.re_extera.utils.Res;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedTextView;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.LaunchActivity;

@SuppressLint("ViewConstructor")
public class GhostPill extends BasePill {
    public static final int PILL_ID = 910003;

    private final ImageView iconView;
    private final AnimatedTextView textView;
    private final LinearLayout layout;
    private final Runnable stateListener = () -> onUpdateData(true);

    public GhostPill(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context, resourcesProvider);

        layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER);
        layout.setMinimumWidth(dp(48));
        layout.setPadding(dp(8), 0, dp(10), 0);
        addView(layout, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 28, Gravity.CENTER_VERTICAL | (org.telegram.messenger.LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT)));

        iconView = new ImageView(context);
        iconView.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        iconView.setImageResource(Res.drawable("ghost", R.drawable.ghost));
        layout.addView(iconView, LayoutHelper.createLinear(16, 16, Gravity.CENTER_VERTICAL, 0, 0, 2, 0));

        textView = new AnimatedTextView(context, true, true, true);
        textView.setTextSize(dp(13));
        textView.setIncludeFontPadding(false);
        textView.setTypeface(AndroidUtilities.bold());
        textView.adaptWidth = true;
        layout.addView(textView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_VERTICAL));

        setLoadingTargetView(layout);
        ScaleStateListAnimator.apply(layout);
        onUpdateData(false);
    }

    @Override
    public long getRefreshInterval() {
        return 0;
    }

    @Override
    public int getPillId() {
        return PILL_ID;
    }

    @Override
    public void onUpdateData(boolean force) {
        boolean enabled = Settings.getGhostModeEnabledGlobal();
        String oldText = textView.getText() != null ? textView.getText().toString() : "";
        String newText = enabled ? Localization.GHOST_PILL_ON : Localization.GHOST_PILL_OFF;
        if (force || !TextUtils.equals(oldText, newText)) {
            if (force) {
                animateSizeChange();
            }
            textView.setText(newText, force);
        }
        updateColors();
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        GhostMenuHelper.addGhostStateListener(stateListener);
        onUpdateData(true);
    }

    @Override
    public void onDetachedFromWindow() {
        GhostMenuHelper.removeGhostStateListener(stateListener);
        super.onDetachedFromWindow();
    }

    @Override
    public void onPillClicked() {
        GhostMenuHelper.toggleGhostMode(LaunchActivity.getSafeLastFragment());
        onUpdateData(true);
    }

    @Override
    public boolean onPillLongClicked() {
        BaseFragment fragment = LaunchActivity.getSafeLastFragment();
        if (fragment == null) {
            return false;
        }
        ItemOptions.makeOptions(fragment, this)
                .add(R.drawable.msg_settings, Localization.GHOST_MODE, () -> fragment.presentFragment(new GhostFragment()))
                .add(R.drawable.msg_plugins, Localization.PILL_STACK_SETTINGS, () -> fragment.presentFragment(new PillStackPreferencesActivity()))
                .setDrawScrim(false)
                .setDimAlpha(0)
                .setDismissOnMoveOutside(true)
                .show();
        return true;
    }

    @Override
    public void updateColors() {
        boolean enabled = Settings.getGhostModeEnabledGlobal();
        int textColor = enabled
                ? getThemedColor(Theme.key_windowBackgroundWhiteGreenText)
                : getThemedColor(Theme.key_windowBackgroundWhiteBlackText, 0.75f);
        int backgroundColor = Theme.isCurrentThemeDark()
                ? getThemedColor(Theme.key_windowBackgroundWhite)
                : Theme.multAlpha(textColor, 0.09f);
        layout.setBackground(Theme.createSimpleSelectorRoundRectDrawable(dp(14), backgroundColor, Theme.multAlpha(textColor, 0.1f)));
        textView.setTextColor(textColor);
        iconView.setColorFilter(new PorterDuffColorFilter(textColor, PorterDuff.Mode.MULTIPLY));
        updateLoadingColors();
    }
}
