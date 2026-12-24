package com.jiran.app.ui.gallery;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.FrameLayout;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.navigation.NavGraph;
import androidx.navigation.fragment.NavHostFragment;
import com.jiran.app.R;

/** FR3.3 offline preview of the Group screens with fictional people, using the app's own navigation graph. */
public final class GroupPreviewActivity extends AppCompatActivity {
    private static final String START = "start";

    static Intent intent(Context context, int destination) {
        return new Intent(context, GroupPreviewActivity.class).putExtra(START, destination);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        FrameLayout frame = new FrameLayout(this);
        frame.setId(R.id.nav_host);
        setContentView(frame);
        if (state != null) { return; }
        NavHostFragment host = new NavHostFragment();
        getSupportFragmentManager().beginTransaction().replace(R.id.nav_host, host).setPrimaryNavigationFragment(host)
                .commitNow();
        NavGraph graph = host.getNavController().getNavInflater().inflate(R.navigation.nav_main);
        graph.setStartDestination(getIntent().getIntExtra(START, R.id.groupCreateFragment));
        host.getNavController().setGraph(graph);
    }
}
