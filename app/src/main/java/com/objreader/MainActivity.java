package com.objreader;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int PICK_OBJ_REQUEST = 41;
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private ObjViewerView viewer;
    private TextView modelName;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(12, 17, 29));
        getWindow().setNavigationBarColor(Color.rgb(12, 17, 29));
        getWindow().getDecorView().setSystemUiVisibility(0);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(14), dp(20), dp(16));
        root.setBackgroundColor(Color.rgb(12, 17, 29));
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView mark = text("◈", 27, Color.rgb(115, 231, 205), true);
        header.addView(mark, new LinearLayout.LayoutParams(dp(42), dp(48)));
        LinearLayout heading = new LinearLayout(this);
        heading.setOrientation(LinearLayout.VERTICAL);
        heading.addView(text("OBJ STUDIO", 15, Color.WHITE, true));
        heading.addView(text("3D MODEL VIEWER", 10, Color.rgb(139, 151, 174), true));
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        TextView format = text("OBJ", 11, Color.rgb(115, 231, 205), true);
        format.setGravity(Gravity.CENTER);
        format.setBackground(roundRect(Color.rgb(25, 45, 54), dp(20)));
        header.addView(format, new LinearLayout.LayoutParams(dp(48), dp(30)));
        root.addView(header, new LinearLayout.LayoutParams(-1, dp(54)));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titleBlock = new LinearLayout(this);
        titleBlock.setOrientation(LinearLayout.VERTICAL);
        modelName = text("Crystal study", 21, Color.WHITE, true);
        titleBlock.addView(modelName);
        titleBlock.addView(text("Drag to orbit  ·  Pinch to zoom", 12, Color.rgb(143, 154, 177), false));
        titleRow.addView(titleBlock, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(titleRow, new LinearLayout.LayoutParams(-1, dp(63)));

        FrameLayout stage = new FrameLayout(this);
        stage.setBackground(roundRect(Color.rgb(18, 26, 42), dp(25)));
        viewer = new ObjViewerView(this);
        stage.addView(viewer, new FrameLayout.LayoutParams(-1, -1));
        TextView hint = text("✦  BUILT-IN MODEL", 10, Color.rgb(157, 177, 201), true);
        hint.setGravity(Gravity.CENTER);
        hint.setBackground(roundRect(Color.rgb(30, 42, 59), dp(18)));
        FrameLayout.LayoutParams hintParams = new FrameLayout.LayoutParams(-2, dp(32), Gravity.TOP | Gravity.START);
        hintParams.setMargins(dp(14), dp(14), 0, 0);
        stage.addView(hint, hintParams);
        root.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout instructions = new LinearLayout(this);
        instructions.setGravity(Gravity.CENTER);
        TextView finger = text("↻", 19, Color.rgb(115, 231, 205), true);
        instructions.addView(finger, new LinearLayout.LayoutParams(dp(30), dp(28)));
        instructions.addView(text("Rotate with one finger  •  Spread to zoom", 12, Color.rgb(151, 163, 186), false));
        root.addView(instructions, new LinearLayout.LayoutParams(-1, dp(46)));

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        Button open = button("Open OBJ", true);
        open.setOnClickListener(v -> chooseObj());
        actions.addView(open, new LinearLayout.LayoutParams(0, dp(52), 1));
        View spacer = new View(this);
        actions.addView(spacer, new LinearLayout.LayoutParams(dp(10), 1));
        Button reset = button("Reset view", false);
        reset.setOnClickListener(v -> viewer.resetView());
        actions.addView(reset, new LinearLayout.LayoutParams(0, dp(52), 1));
        root.addView(actions, new LinearLayout.LayoutParams(-1, dp(52)));

        try (InputStream input = getAssets().open("crystal.obj")) {
            viewer.setModel(ObjModel.parse(input));
        } catch (Exception exception) {
            Toast.makeText(this, "Couldn't load the built-in model.", Toast.LENGTH_LONG).show();
        }
    }

    private void chooseObj() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"model/obj", "application/octet-stream", "text/plain"});
        startActivityForResult(intent, PICK_OBJ_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_OBJ_REQUEST || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        loader.execute(() -> {
            try (InputStream input = getContentResolver().openInputStream(uri)) {
                if (input == null) throw new IllegalArgumentException("The selected file couldn't be opened.");
                ObjModel model = ObjModel.parse(input);
                runOnUiThread(() -> {
                    viewer.setModel(model);
                    modelName.setText(uri.getLastPathSegment() == null ? "OBJ model" : uri.getLastPathSegment());
                });
            } catch (Exception exception) {
                runOnUiThread(() -> Toast.makeText(this, "Couldn't read this OBJ file: " + exception.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    @Override
    protected void onDestroy() {
        loader.shutdown();
        super.onDestroy();
    }

    private Button button(String label, boolean primary) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setTextColor(primary ? Color.rgb(13, 30, 34) : Color.rgb(227, 234, 245));
        button.setBackground(roundRect(primary ? Color.rgb(115, 231, 205) : Color.rgb(31, 41, 58), dp(16)));
        return button;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private GradientDrawable roundRect(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        return shape;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
