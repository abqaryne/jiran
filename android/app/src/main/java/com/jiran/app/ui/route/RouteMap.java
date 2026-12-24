package com.jiran.app.ui.route;

import android.content.Context;
import androidx.annotation.ColorRes;
import androidx.core.content.ContextCompat;
import com.jiran.app.R;
import com.jiran.app.domain.rooms.TransitRoute;
import java.util.ArrayList;
import java.util.List;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.layers.CircleLayer;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.LineString;
import org.maplibre.geojson.MultiPoint;
import org.maplibre.geojson.Point;

/**
 * Draws a trip on the map: rides as a solid line, walks as dashes, stops as dots. The server sends no road shape, so
 * the lines are straight and the page says so. Tiles: OpenFreeMap (OpenStreetMap data, free, no key; PRD section 9).
 */
final class RouteMap {
    static final String STYLE = "https://tiles.openfreemap.org/styles/positron";

    private RouteMap() { }

    static void show(Context context, MapLibreMap map, TransitRoute route, Runnable onShown) {
        int edge = context.getResources().getDimensionPixelSize(R.dimen.spacing_48);
        LatLngBounds.Builder bounds = new LatLngBounds.Builder();
        for (TransitRoute.Point point : points(route)) { bounds.include(new LatLng(point.latitude, point.longitude)); }
        map.setStyle(new Style.Builder().fromUri(STYLE), style -> {
            lines(style, "route-walk", route.lines(true), color(context, R.color.color_text_primary), true);
            lines(style, "route-ride", route.lines(false), color(context, R.color.color_brand_primary), false);
            List<TransitRoute.Point> stops = new ArrayList<>();
            for (TransitRoute.Step step : route.steps) {
                if (step.stops.isEmpty()) { continue; }
                stops.add(step.stops.get(0));
                stops.add(step.stops.get(step.stops.size() - 1));
            }
            dots(style, "route-stops", stops, color(context, R.color.color_bg_surface),
                    color(context, R.color.color_brand_primary), 5f);
            List<TransitRoute.Point> ends = new ArrayList<>();
            ends.add(route.origin);
            ends.add(route.destination);
            dots(style, "route-ends", ends, color(context, R.color.color_text_primary),
                    color(context, R.color.color_bg_surface), 8f);
            map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), edge));
            onShown.run();
        });
    }

    private static List<TransitRoute.Point> points(TransitRoute route) {
        List<TransitRoute.Point> points = new ArrayList<>();
        points.add(route.origin);
        points.add(route.destination);
        for (TransitRoute.Step step : route.steps) { points.addAll(step.stops); }
        return points;
    }

    private static List<Point> geo(List<TransitRoute.Point> points) {
        List<Point> geo = new ArrayList<>();
        for (TransitRoute.Point point : points) { geo.add(Point.fromLngLat(point.longitude, point.latitude)); }
        return geo;
    }

    private static void lines(Style style, String id, List<List<TransitRoute.Point>> lines, int color, boolean dashed) {
        List<Feature> features = new ArrayList<>();
        for (List<TransitRoute.Point> line : lines) {
            features.add(Feature.fromGeometry(LineString.fromLngLats(geo(line))));
        }
        style.addSource(new GeoJsonSource(id, FeatureCollection.fromFeatures(features)));
        LineLayer layer = new LineLayer(id, id);
        layer.setProperties(PropertyFactory.lineColor(color), PropertyFactory.lineWidth(4f));
        if (dashed) { layer.setProperties(PropertyFactory.lineDasharray(new Float[] {1f, 1f})); }
        style.addLayer(layer);
    }

    private static void dots(Style style, String id, List<TransitRoute.Point> points, int fill, int stroke, float size) {
        style.addSource(new GeoJsonSource(id, Feature.fromGeometry(MultiPoint.fromLngLats(geo(points)))));
        CircleLayer layer = new CircleLayer(id, id);
        layer.setProperties(PropertyFactory.circleColor(fill), PropertyFactory.circleRadius(size),
                PropertyFactory.circleStrokeColor(stroke), PropertyFactory.circleStrokeWidth(3f));
        style.addLayer(layer);
    }

    private static int color(Context context, @ColorRes int color) { return ContextCompat.getColor(context, color); }
}
