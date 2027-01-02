package com.jiran.app.ui.common;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.widget.TextViewCompat;
import com.jiran.app.R;

/** One short line that opens the details below it, for text most students do not need. Closed at first. */
public class FoldTextView extends LinearLayout {
    private final TextView title;
    private final TextView details;

    public FoldTextView(Context context) { this(context, null); }

    public FoldTextView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        title = new TextView(context);
        TextViewCompat.setTextAppearance(title, R.style.TextAppearance_Jiran_Meta);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setMinHeight(getResources().getDimensionPixelSize(R.dimen.touch_target_min));
        title.setCompoundDrawablePadding(getResources().getDimensionPixelSize(R.dimen.spacing_4));
        TextViewCompat.setCompoundDrawableTintList(title, title.getTextColors());
        title.setOnClickListener(ignored -> open(details().getVisibility() != VISIBLE));
        addView(title, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        details = new TextView(context);
        TextViewCompat.setTextAppearance(details, R.style.TextAppearance_Jiran_Caption);
        addView(details, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        open(false);
    }

    /** Hidden when there is nothing to open. */
    public void show(CharSequence line, CharSequence more) {
        title.setText(line);
        details.setText(more);
        setVisibility(more.length() == 0 ? View.GONE : View.VISIBLE);
    }

    private TextView details() { return details; }

    private void open(boolean open) {
        details.setVisibility(open ? VISIBLE : GONE);
        title.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0,
                open ? R.drawable.ic_expand_less : R.drawable.ic_expand_more, 0);
        ViewCompat.setStateDescription(title, getContext().getString(open ? R.string.fold_open : R.string.fold_closed));
    }
}
