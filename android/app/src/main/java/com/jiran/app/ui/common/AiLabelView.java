package com.jiran.app.ui.common;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.TouchDelegate;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.jiran.app.R;
import com.jiran.app.domain.ai.AiFeature;

/**
 * FR6.3: the one "AI-generated" label for every AI output (Figma badge, plus an info icon). A tap explains what the
 * label means for that output. XML: app:aiFeature="search_filters|match_reasons|contract_check". Show it only for text
 * the AI wrote: hide it when the server used its rule fallback ({@code aiGenerated == false}).
 *
 * <p>The badge is 26 dp high, so its touch area is widened to 48 dp inside the nearest parent with room for it.
 */
public final class AiLabelView extends BadgeView {
    private final ViewTreeObserver.OnGlobalLayoutListener onLayout = this::widenTouchArea;
    private AiFeature feature = AiFeature.CONTRACT_CHECK;
    private Runnable onReport;
    private View touchHost;
    private TouchDelegate delegate;
    private Rect touchArea;

    public AiLabelView(Context context) { this(context, null); }

    public AiLabelView(Context context, AttributeSet attrs) { this(context, attrs, 0); }

    public AiLabelView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        if (attrs != null) {
            TypedArray array = context.obtainStyledAttributes(attrs, R.styleable.AiLabelView);
            feature = AiFeature.values()[array.getInt(R.styleable.AiLabelView_aiFeature, feature.ordinal())];
            array.recycle();
        }
        setText(R.string.ai_label);
        setStatus(Status.NEUTRAL);
        int size = getResources().getDimensionPixelSize(R.dimen.icon_size_small) - 2;
        setCompoundDrawablesRelative(icon(R.drawable.ic_auto_awesome, size), null, icon(R.drawable.ic_info, size), null);
        setOnClickListener(label -> explain());
        ViewCompat.replaceAccessibilityAction(this, AccessibilityActionCompat.ACTION_CLICK,
                context.getString(R.string.ai_label_action), null);
    }

    private Drawable icon(int id, int size) {
        Drawable icon = AppCompatResources.getDrawable(getContext(), id);
        if (icon != null) { icon.setBounds(0, 0, size, size); }
        return icon;
    }

    public void setFeature(AiFeature value) { feature = value; }

    /** Adds "Report a wrong result" to the help, for a screen without its own report link. */
    public void setOnReport(@Nullable Runnable action) { onReport = action; }

    private void explain() {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(getContext())
                .setTitle(R.string.ai_label)
                .setMessage(help(feature))
                .setPositiveButton(R.string.ai_label_close, null);
        if (onReport != null) {
            dialog.setNeutralButton(R.string.ai_report_title, (shown, which) -> onReport.run());
        }
        dialog.show();
    }

    @StringRes private static int help(AiFeature feature) {
        switch (feature) {
            case SEARCH_FILTERS: return R.string.ai_help_search;
            case MATCH_REASONS: return R.string.ai_help_match;
            default: return R.string.ai_help_contract;
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnGlobalLayoutListener(onLayout);
    }

    @Override protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnGlobalLayoutListener(onLayout);
        clearTouchArea();
        super.onDetachedFromWindow();
    }

    private void widenTouchArea() {
        int min = getResources().getDimensionPixelSize(R.dimen.touch_target_min);
        ViewGroup host = touchHost(min);
        if (!isShown() || host == null) {
            clearTouchArea();
            return;
        }
        Rect label = boundsIn(host);
        int left = start(label.left, label.right, host.getWidth(), min);
        int top = start(label.top, label.bottom, host.getHeight(), min);
        Rect area = new Rect(left, top, left + Math.max(min, label.width()), top + Math.max(min, label.height()));
        if (host == touchHost && area.equals(touchArea) && host.getTouchDelegate() == delegate) { return; }
        clearTouchArea();
        touchHost = host;
        touchArea = area;
        delegate = new TouchDelegate(area, this);
        host.setTouchDelegate(delegate);
    }

    /** The nearest parent where a centred touch area fits, else the nearest one that is tall enough, else null. */
    @Nullable private ViewGroup touchHost(int min) {
        ViewGroup tall = null;
        for (ViewParent parent = getParent(); parent instanceof ViewGroup; parent = parent.getParent()) {
            ViewGroup host = (ViewGroup) parent;
            if (host.getHeight() < min) { continue; }
            if (tall == null) { tall = host; }
            Rect label = boundsIn(host);
            int spare = Math.max(0, min - label.height()) / 2;
            if (label.top >= spare && label.bottom + spare <= host.getHeight()) { return host; }
        }
        return tall;
    }

    private Rect boundsIn(ViewGroup host) {
        Rect bounds = new Rect(0, 0, getWidth(), getHeight());
        host.offsetDescendantRectToMyCoords(this, bounds);
        return bounds;
    }

    private void clearTouchArea() {
        if (touchHost != null && touchHost.getTouchDelegate() == delegate) { touchHost.setTouchDelegate(null); }
        touchHost = null;
        touchArea = null;
        delegate = null;
    }

    /** Where a span of at least {@code min} starts so that it covers from..to, is centred, and stays inside 0..size. */
    static int start(int from, int to, int size, int min) {
        int length = Math.max(min, to - from);
        int centred = from - (length - (to - from)) / 2;
        return Math.max(0, Math.min(centred, size - length));
    }
}
