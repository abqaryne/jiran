package com.jiran.app.ui.rooms;

import android.os.Bundle;
import com.jiran.app.domain.rooms.RoomFilter;

/**
 * E3.5: the Filters sheet (E3.2) opened from the AI search. It either changes the AI's draft, where nothing is searched
 * yet, or sets the real filters by hand ("Search without AI") and then returns to the rooms.
 */
public final class SearchFiltersSheet extends FiltersBottomSheet {
    private static final String ARG_DRAFT = "draft";

    static SearchFiltersSheet create(boolean draft) {
        SearchFiltersSheet sheet = new SearchFiltersSheet();
        Bundle args = new Bundle();
        args.putBoolean(ARG_DRAFT, draft);
        sheet.setArguments(args);
        return sheet;
    }

    private boolean isDraft() {
        return requireArguments().getBoolean(ARG_DRAFT);
    }

    private PlainSearchFragment search() {
        return (PlainSearchFragment) requireParentFragment();
    }

    @Override protected RoomFilter startingFilter() {
        return isDraft() ? search().draft() : super.startingFilter();
    }

    @Override protected void useFilter(RoomFilter filter) {
        if (isDraft()) {
            search().changeDraft(filter);
        } else {
            super.useFilter(filter);
            search().closeSearch();
        }
    }
}
