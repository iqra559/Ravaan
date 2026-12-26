package com.example.mdaproject.presentation.passenger;

import android.content.res.ColorStateList;
import android.widget.ImageButton;

import androidx.annotation.ColorRes;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.example.mdaproject.R;

/** Icon, colour and spoken label of a bookmark button. */
final class Bookmarks {

    private Bookmarks() {
    }

    static void show(ImageButton button, boolean saved, String name,
                     @ColorRes int savedColor, @ColorRes int unsavedColor) {
        button.setImageResource(saved ? R.drawable.ic_bookmark_filled : R.drawable.ic_bookmark);
        ImageViewCompat.setImageTintList(button, ColorStateList.valueOf(
                ContextCompat.getColor(button.getContext(), saved ? savedColor : unsavedColor)));
        button.setContentDescription(button.getContext().getString(
                saved ? R.string.remove_saved_item : R.string.save_item, name));
    }
}
