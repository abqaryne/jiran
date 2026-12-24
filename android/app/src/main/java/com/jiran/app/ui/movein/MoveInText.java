package com.jiran.app.ui.movein;

import android.content.Context;
import com.jiran.app.R;
import com.jiran.app.data.MoveIn;
import com.jiran.app.ui.listing.RoomPricesViewModel;
import java.math.BigInteger;

/** Labels shared by the move-in card and the Confirm move-in screen. */
final class MoveInText {
    private MoveInText() { }

    static String host(Context context, MoveIn moveIn) {
        return moveIn.hostName == null ? context.getString(R.string.move_in_the_host) : moveIn.hostName;
    }

    static String title(Context context, MoveIn moveIn) {
        return context.getString(R.string.move_in_title, host(context, moveIn));
    }

    static String room(Context context, MoveIn moveIn) {
        return context.getString("master".equals(moveIn.roomType) ? R.string.room_prices_master
                : "medium".equals(moveIn.roomType) ? R.string.room_prices_medium : R.string.room_prices_small);
    }

    static String place(Context context, MoveIn moveIn) {
        return moveIn.unit == null ? moveIn.buildingName
                : context.getString(R.string.move_in_place, moveIn.buildingName, moveIn.unit);
    }

    static String price(Context context, MoveIn moveIn) {
        return context.getString(R.string.room_prices_money,
                RoomPricesViewModel.display(BigInteger.valueOf(moveIn.priceSen)));
    }
}
