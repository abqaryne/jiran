package com.jiran.app.ui.common;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.annotation.ColorRes;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.jiran.app.R;
import com.jiran.app.databinding.ComponentTabBarBinding;

/**
 * Figma: Tab bar + Post button. A floating white pill with Home, Rooms, Housemates and Unit, and a blue Post button.
 * Behind it the page fades out, so text that scrolls past does not mix with the bar. The selected tab shows its filled icon in ink. Listen with {@link #setOnTabListener(OnTabListener)}.
 */
public class JiranTabBar extends FrameLayout {

    /** The four main tabs. */
    public enum Tab { HOME, ROOMS, MATCH, UNIT }

    /** Receives taps on the tabs and on Post. */
    public interface OnTabListener {
        void onTabSelected(Tab tab);

        void onPostClicked();
    }

    /** The tabs have a fixed width, so a larger font would cut the labels. A long press shows the label large. */
    private static final float MAX_LABEL_SCALE = 1f;
    private final ComponentTabBarBinding binding;
    private OnTabListener listener;

    public JiranTabBar(Context context) {
        this(context, null);
    }

    public JiranTabBar(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public JiranTabBar(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setClipChildren(false);
        setClipToPadding(false);
        binding = ComponentTabBarBinding.inflate(LayoutInflater.from(context), this, true);
        bind(binding.tabHome, Tab.HOME);
        bind(binding.tabRooms, Tab.ROOMS);
        bind(binding.tabMatch, Tab.MATCH);
        bind(binding.tabUnit, Tab.UNIT);
        limitLabel(binding.postLabel);
        ViewCompat.setTooltipText(binding.postButton, getContext().getString(R.string.tab_post));
        binding.postButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onPostClicked();
            }
        });
        setPageColor(R.color.color_bg_surface);
        setSelectedTab(Tab.HOME);
        int above = getResources().getDimensionPixelSize(R.dimen.spacing_24);
        int margin = getResources().getDimensionPixelSize(R.dimen.spacing_16);
        int gap = getResources().getDimensionPixelSize(R.dimen.spacing_4);
        setPadding(0, above, 0, margin);
        // The bar stays above the system's gesture line or its three buttons.
        ViewCompat.setOnApplyWindowInsetsListener(this, (view, insets) -> {
            int system = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            view.setPadding(0, above, 0, Math.max(margin, system + gap));
            return insets;
        });
    }

    /** The colour at the bottom of the page: the fade behind the bar ends in it. */
    public void setPageColor(@ColorRes int color) {
        int page = ContextCompat.getColor(getContext(), color);
        setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[] {
                page, ColorUtils.setAlphaComponent(page, 0xD9), ColorUtils.setAlphaComponent(page, 0)}));
    }

    private void bind(ViewGroup view, Tab tab) {
        TextView label = (TextView) view.getChildAt(1);
        limitLabel(label);
        ViewCompat.setTooltipText(view, label.getText());
        view.setOnClickListener(v -> {
            if (listener != null) {
                listener.onTabSelected(tab);
            }
        });
    }

    private void limitLabel(TextView label) {
        float scale = getResources().getConfiguration().fontScale;
        if (scale > MAX_LABEL_SCALE) {
            label.setTextSize(TypedValue.COMPLEX_UNIT_PX, label.getTextSize() * MAX_LABEL_SCALE / scale);
        }
    }

    public void setOnTabListener(OnTabListener listener) {
        this.listener = listener;
    }

    /** Marks one tab as selected (filled icon, ink colour). Does not fire the listener. */
    public void setSelectedTab(Tab tab) {
        binding.tabHome.setSelected(tab == Tab.HOME);
        binding.tabRooms.setSelected(tab == Tab.ROOMS);
        binding.tabMatch.setSelected(tab == Tab.MATCH);
        binding.tabUnit.setSelected(tab == Tab.UNIT);
    }
}
