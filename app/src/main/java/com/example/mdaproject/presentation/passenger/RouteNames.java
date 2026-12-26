package com.example.mdaproject.presentation.passenger;

import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ImageSpan;
import android.widget.TextView;

import androidx.appcompat.content.res.AppCompatResources;

import com.example.mdaproject.R;

/** Shows "From [two-way arrow] To" using a vector icon, not a font character. */
final class RouteNames {

    private RouteNames() {
    }

    static void show(TextView view, String from, String to) {
        Drawable arrow = AppCompatResources.getDrawable(view.getContext(), R.drawable.ic_two_way)
                .mutate();
        arrow.setTint(view.getCurrentTextColor());
        arrow.setBounds(0, 0, arrow.getIntrinsicWidth(), arrow.getIntrinsicHeight());

        SpannableStringBuilder text = new SpannableStringBuilder(from).append("  ");
        int position = text.length();
        text.append(" ").setSpan(new ImageSpan(arrow, ImageSpan.ALIGN_BASELINE),
                position, position + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.append("  ").append(to);
        view.setText(text);
        // Screen readers cannot read the icon.
        view.setContentDescription(view.getContext().getString(R.string.route_name_spoken, from, to));
    }
}
