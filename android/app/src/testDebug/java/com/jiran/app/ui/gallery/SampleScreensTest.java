package com.jiran.app.ui.gallery;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.jiran.app.data.Expense;
import com.jiran.app.domain.rooms.VacantRoomCard;
import com.jiran.app.ui.unit.UnitDataSource;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/** T3.1: no screen of the sample app may reach Firebase or the Worker. */
public class SampleScreensTest {
    /** A screen that makes its own data source must have a sample version, also a screen that is added later. */
    @Test public void everyScreenWithItsOwnDataSourceHasASample() throws Exception {
        String graph = new String(Files.readAllBytes(new File("src/main/res/navigation/nav_main.xml").toPath()),
                StandardCharsets.UTF_8);
        Matcher names = Pattern.compile("android:name=\"(com\\.jiran\\.app\\.ui\\.[A-Za-z.]+Fragment)\"").matcher(graph);
        List<String> missing = new ArrayList<>();
        int screens = 0;
        while (names.find()) {
            screens++;
            for (Method method : Class.forName(names.group(1)).getDeclaredMethods()) {
                if (method.getName().matches("create\\w*(Repository|Gateway|DataSource)")
                        && !method.getReturnType().getSimpleName().equals("GroupRepository")
                        && !SampleScreens.has(names.group(1))) {
                    missing.add(names.group(1));
                }
            }
        }
        assertTrue(screens > 20);
        assertEquals(new ArrayList<String>(), missing);
    }

    @Test public void theSampleHouseholdStartsWithTheMoveIn() {
        SampleUnitDataSource unit = SampleUnitDataSource.INSTANCE;
        unit.reset();
        assertEquals(null, membership(unit));
        unit.moveIn("Fictional Unit");
        assertEquals("sample-household", membership(unit));
        List<Expense> expenses = new ArrayList<>();
        unit.loadExpenses("sample-household", new UnitDataSource.Callback<List<Expense>>() {
            @Override public void onSuccess(List<Expense> loaded) { expenses.addAll(loaded); }

            @Override public void onError(Exception error) { throw new AssertionError(error); }
        });
        for (Expense expense : expenses) {
            long sum = 0;
            for (Expense.Share share : expense.splitAmong) { sum += share.shareSen; }
            assertEquals(expense.amountSen, sum);
        }
        unit.reset();
    }

    /** Enough Rooms to scroll through, each with its own photo. */
    @Test public void everyVacantRoomHasItsOwnPhoto() {
        Set<Integer> photos = new HashSet<>();
        List<VacantRoomCard> rooms = SampleRoomDetailsRepository.INSTANCE.vacantRooms();
        assertEquals(13, rooms.size());
        for (VacantRoomCard room : rooms) { photos.add(SamplePhotos.resource(room.photoUrl)); }
        assertEquals(rooms.size(), photos.size());
    }

    private static String membership(SampleUnitDataSource unit) {
        String[] id = new String[1];
        unit.loadMembership(new UnitDataSource.Callback<String>() {
            @Override public void onSuccess(String loaded) { id[0] = loaded; }

            @Override public void onError(Exception error) { throw new AssertionError(error); }
        });
        return id[0];
    }
}
