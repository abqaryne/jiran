package com.jiran.app.ui.route;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.jiran.app.R;
import com.jiran.app.data.TransitRouteGateway;
import com.jiran.app.data.WorkerTransitRouteGateway;
import com.jiran.app.databinding.FragmentTransitRouteBinding;
import com.jiran.app.databinding.ItemRouteStepBinding;
import com.jiran.app.domain.rooms.StopName;
import com.jiran.app.domain.rooms.TransitRoute;
import com.jiran.app.domain.rooms.VacantRoomCard;
import com.jiran.app.ui.common.BadgeView;
import com.jiran.app.ui.common.InfoBannerView;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.maplibre.android.MapLibre;
import org.maplibre.android.maps.MapView;

/** E4.4 Public transport route (FR4.3, Figma "Public transport route" 50:2352): the map and the steps of one trip. */
public class TransitRouteFragment extends Fragment {
    private static final String ARG_LISTING = "listingId";
    private static final String ARG_HOUSEHOLD = "householdId";
    private static final String ARG_ROOM = "roomId";
    private static final String ARG_FACULTY = "faculty";
    /** Timetables and students are in Malaysia, whatever the phone is set to. */
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("H:mm", Locale.ROOT)
            .withZone(ZoneId.of("Asia/Kuala_Lumpur"));
    /** Without a network the map waits and reports nothing, so the page says it after this time. */
    private static final long MAP_WAIT_MILLIS = 5000;
    private FragmentTransitRouteBinding binding;
    private TransitRouteViewModel model;
    private MapView map;
    private boolean drawn;
    private final Runnable mapLate = () -> showMapFailed(true);

    public static Bundle args(String listingId, String roomId, String faculty) {
        Bundle args = new Bundle();
        args.putString(ARG_LISTING, listingId);
        args.putString(ARG_ROOM, roomId);
        args.putString(ARG_FACULTY, faculty);
        return args;
    }

    /** E7.3: from the student's own Unit instead of a Room. */
    public static Bundle unitArgs(String householdId, String faculty) {
        Bundle args = new Bundle();
        args.putString(ARG_HOUSEHOLD, householdId);
        args.putString(ARG_FACULTY, faculty);
        return args;
    }

    protected TransitRouteGateway createGateway() { return new WorkerTransitRouteGateway(); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        Bundle args = requireArguments();
        model = new ViewModelProvider(this, new ViewModelProvider.Factory() {
            @NonNull @Override @SuppressWarnings("unchecked")
            public <T extends ViewModel> T create(@NonNull Class<T> type) {
                TransitRouteGateway gateway = createGateway();
                String household = args.getString(ARG_HOUSEHOLD, "");
                if (!household.isEmpty()) {
                    return (T) new TransitRouteViewModel((listing, room, callback) ->
                            gateway.loadForUnit(household, callback), "", "");
                }
                return (T) new TransitRouteViewModel(gateway, args.getString(ARG_LISTING, ""),
                        args.getString(ARG_ROOM, ""));
            }
        }).get(TransitRouteViewModel.class);
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        // Before the layout: MapView needs it.
        MapLibre.getInstance(requireContext());
        binding = FragmentTransitRouteBinding.inflate(inflater, container, false);
        map = binding.routeMap;
        map.onCreate(state);
        drawn = false;
        return binding.getRoot();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            target.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
        binding.routeBack.setOnClickListener(button -> NavHostFragment.findNavController(this).popBackStack());
        binding.routeRetry.setOnClickListener(button -> model.load());
        String faculty = requireArguments().getString(ARG_FACULTY, "");
        binding.routeSubtitle.setText(getString(R.string.route_subtitle, faculty));
        map.addOnDidFailLoadingMapListener(error -> showMapFailed(true));
        model.changes().observe(getViewLifecycleOwner(), ignored -> render());
    }

    private void render() {
        if (binding == null) { return; }
        TransitRouteViewModel.State state = model.state();
        boolean ready = state == TransitRouteViewModel.State.READY;
        boolean loading = state == TransitRouteViewModel.State.LOADING;
        binding.routeProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.routeContent.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.routeMapFrame.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.routeMessage.setVisibility(ready || loading ? View.GONE : View.VISIBLE);
        binding.routeRetry.setVisibility(state == TransitRouteViewModel.State.ERROR ? View.VISIBLE : View.GONE);
        if (ready) {
            renderRoute(model.route());
        } else if (!loading) {
            boolean failed = state == TransitRouteViewModel.State.ERROR;
            binding.routeMessage.setKind(failed ? InfoBannerView.Kind.WARNING : InfoBannerView.Kind.INFO);
            binding.routeMessage.setText(getString(failed ? R.string.route_error
                    : state == TransitRouteViewModel.State.NO_TRIP ? R.string.route_none : R.string.route_unavailable));
        }
    }

    private void renderRoute(TransitRoute route) {
        binding.routeSample.setVisibility(route.sample ? View.VISIBLE : View.GONE);
        binding.routeLeave.setText(clock(route.departAtMillis));
        binding.routeArrive.setText(clock(route.arriveAtMillis));
        binding.routeFare.setText(route.fareSen == null ? getString(R.string.route_fare_unknown)
                : VacantRoomCard.formatRinggit(route.fareSen));
        binding.routeSummary.setText(getString(R.string.route_summary, TransitRoute.minutes(route.durationSeconds),
                route.transfers == 0 ? getString(R.string.route_no_change)
                        : getResources().getQuantityString(R.plurals.route_changes, route.transfers, route.transfers)));
        binding.routeSteps.removeAllViews();
        for (int i = 0; i < route.steps.size(); i++) {
            step(route.steps.get(i), i > 0 && route.steps.get(i - 1).type == TransitRoute.Type.WALK);
        }
        ItemRouteStepBinding end = row(route.arriveAtMillis);
        end.stepIcon.setImageResource(R.drawable.ic_school);
        end.stepTitle.setText(getString(R.string.route_arrive_at, requireArguments().getString(ARG_FACULTY, "")));
        end.stepDetail.setVisibility(View.GONE);
        end.stepLine.setVisibility(View.INVISIBLE);
        binding.routeNote.setText(getString(R.string.route_note)
                + (route.areaCentre ? " " + getString(R.string.route_note_centre) : ""));
        binding.routeAbout.show(getString(R.string.fold_about), about(route));
        if (!drawn) {
            drawn = true;
            map.getMapAsync(ready -> {
                if (binding != null) { RouteMap.show(requireContext(), ready, route, () -> showMapFailed(false)); }
            });
            binding.routeMapFailed.postDelayed(mapLate, MAP_WAIT_MILLIS);
        }
    }

    private void showMapFailed(boolean failed) {
        if (binding == null) { return; }
        binding.routeMapFailed.removeCallbacks(mapLate);
        binding.routeMapFailed.setVisibility(failed ? View.VISIBLE : View.GONE);
    }

    private ItemRouteStepBinding row(long at) {
        ItemRouteStepBinding row = ItemRouteStepBinding.inflate(getLayoutInflater(), binding.routeSteps, true);
        row.stepTime.setText(clock(at));
        return row;
    }

    /** After a walk the step above already names the stop, so the ride does not repeat it. */
    private void step(TransitRoute.Step step, boolean afterWalk) {
        ItemRouteStepBinding row = row(step.departAtMillis);
        row.stepIcon.setImageResource(icon(step.type));
        if (step.type == TransitRoute.Type.WALK) {
            row.stepTitle.setText(step.to != null ? getString(R.string.route_walk_to, StopName.readable(step.to))
                    : getString(R.string.route_walk_to, requireArguments().getString(ARG_FACULTY, "")));
            row.stepDetail.setText(getString(R.string.route_walk_detail, step.minutes(),
                    VacantRoomCard.formatDistance((int) step.distanceMetres)));
            return;
        }
        row.stepLine.setBackgroundResource(R.color.color_brand_primary);
        row.stepTitle.setText(afterWalk ? ride(step)
                : getString(R.string.route_board, ride(step), StopName.readable(step.from)));
        String time = getString(R.string.route_ride, step.minutes());
        if (step.waitSeconds > 0) {
            time += " · " + getString(R.string.route_wait, TransitRoute.minutes(step.waitSeconds));
        }
        row.stepDetail.setText(getString(R.string.route_get_off, StopName.readable(step.to)) + "\n" + time);
        if (!step.passed().isEmpty()) {
            List<String> names = new ArrayList<>();
            for (TransitRoute.Point stop : step.passed()) { names.add(StopName.readable(stop.name)); }
            row.stepStops.show(getResources().getQuantityString(R.plurals.route_stops, names.size(), names.size()),
                    String.join("\n", names));
        }
        row.stepBadge.setVisibility(View.VISIBLE);
        row.stepBadge.setStatus(BadgeView.Status.WARNING);
        row.stepBadge.setIcon(R.drawable.ic_schedule);
        row.stepBadge.setText(step.estimated ? R.string.route_estimated : R.string.route_scheduled);
    }

    private String ride(TransitRoute.Step step) {
        return getString(step.type == TransitRoute.Type.BUS ? R.string.route_bus
                : step.type == TransitRoute.Type.RAIL ? R.string.route_rail : R.string.route_shuttle, step.line);
    }

    private static int icon(TransitRoute.Type type) {
        switch (type) {
            case RAIL: return R.drawable.ic_train;
            case WALK: return R.drawable.ic_directions_walk;
            default: return R.drawable.ic_directions_bus;
        }
    }

    /** What a student rarely needs, and the credits that the data licences ask for. */
    private String about(TransitRoute route) {
        List<String> lines = new ArrayList<>();
        lines.add(getString(R.string.route_note_map));
        lines.addAll(route.warnings);
        List<String> sources = new ArrayList<>();
        if (route.routeSource != null) { sources.add(route.routeSource); }
        if (route.costSource != null && !sources.contains(route.costSource)) { sources.add(route.costSource); }
        if (!sources.isEmpty()) { lines.add(getString(R.string.commute_card_sources, String.join(", ", sources))); }
        return String.join("\n", lines);
    }

    private static String clock(long at) { return CLOCK.format(Instant.ofEpochMilli(at)); }

    @Override public void onStart() {
        super.onStart();
        map.onStart();
    }

    @Override public void onResume() {
        super.onResume();
        map.onResume();
    }

    @Override public void onPause() {
        map.onPause();
        super.onPause();
    }

    @Override public void onStop() {
        map.onStop();
        super.onStop();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        if (map != null) { map.onSaveInstanceState(out); }
    }

    @Override public void onLowMemory() {
        super.onLowMemory();
        if (map != null) { map.onLowMemory(); }
    }

    @Override public void onDestroyView() {
        map.onDestroy();
        map = null;
        binding = null;
        super.onDestroyView();
    }
}
