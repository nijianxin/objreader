package com.objreader;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class ObjViewerView extends View {
    private static final class ProjectedFace {
        final float[] x = new float[3];
        final float[] y = new float[3];
        final float depth;
        final int color;

        ProjectedFace(float depth, int color) {
            this.depth = depth;
            this.color = color;
        }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF halo = new RectF();
    private ObjModel model;
    private float yaw = -0.55f;
    private float pitch = 0.18f;
    private float zoom = 1f;
    private float lastX, lastY, lastDistance;

    ObjViewerView(Context context) {
        super(context);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dp(1));
        linePaint.setColor(0x2075a9ff);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    void setModel(ObjModel model) {
        this.model = model;
        resetView();
    }

    void resetView() {
        yaw = -0.55f;
        pitch = 0.18f;
        zoom = 1f;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x102cbbab);
        halo.set(cx - getWidth() * .34f, cy - getHeight() * .29f, cx + getWidth() * .34f, cy + getHeight() * .29f);
        canvas.drawOval(halo, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1));
        paint.setColor(0x123c6684);
        for (int i = 0; i < 5; i++) {
            float radius = dp(55 + i * 27);
            canvas.drawOval(cx - radius, cy + getHeight() * .2f - radius * .14f,
                    cx + radius, cy + getHeight() * .2f + radius * .14f, paint);
        }
        if (model == null) return;

        float scale = Math.min(getWidth(), getHeight()) * .34f * zoom;
        float cosY = (float) Math.cos(yaw), sinY = (float) Math.sin(yaw);
        float cosP = (float) Math.cos(pitch), sinP = (float) Math.sin(pitch);
        float[][] rotated = new float[model.vertices.length][3];
        for (int i = 0; i < model.vertices.length; i++) {
            float[] v = model.vertices[i];
            float x = v[0] * cosY - v[2] * sinY;
            float z = v[0] * sinY + v[2] * cosY;
            rotated[i][0] = x;
            rotated[i][1] = v[1] * cosP - z * sinP;
            rotated[i][2] = v[1] * sinP + z * cosP;
        }

        List<ProjectedFace> visible = new ArrayList<>(model.faces.size());
        for (ObjModel.Face face : model.faces) {
            float[] a = rotated[face.vertices[0]], b = rotated[face.vertices[1]], c = rotated[face.vertices[2]];
            float abx = b[0] - a[0], aby = b[1] - a[1], abz = b[2] - a[2];
            float acx = c[0] - a[0], acy = c[1] - a[1], acz = c[2] - a[2];
            float nx = aby * acz - abz * acy, ny = abz * acx - abx * acz, nz = abx * acy - aby * acx;
            float normalLength = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (normalLength < 0.00001f) continue;
            nx /= normalLength; ny /= normalLength; nz /= normalLength;
            float light = .42f + .58f * Math.max(0, (nx * -.35f + ny * -.45f + nz * .82f));
            int shaded = shade(face.color, light);
            ProjectedFace projected = new ProjectedFace((a[2] + b[2] + c[2]) / 3f, shaded);
            project(a, projected, 0, cx, cy, scale);
            project(b, projected, 1, cx, cy, scale);
            project(c, projected, 2, cx, cy, scale);
            visible.add(projected);
        }
        visible.sort(Comparator.comparingDouble(face -> face.depth));
        Path path = new Path();
        for (ProjectedFace face : visible) {
            path.reset();
            path.moveTo(face.x[0], face.y[0]);
            path.lineTo(face.x[1], face.y[1]);
            path.lineTo(face.x[2], face.y[2]);
            path.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(face.color);
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(.7f));
            paint.setColor(0x55313e63);
            canvas.drawPath(path, paint);
        }
    }

    private void project(float[] point, ProjectedFace target, int index, float cx, float cy, float scale) {
        float perspective = 4f / (4f - point[2]);
        target.x[index] = cx + point[0] * scale * perspective;
        target.y[index] = cy - point[1] * scale * perspective;
    }

    private int shade(int color, float factor) {
        int red = Math.min(255, Math.round(((color >> 16) & 255) * factor));
        int green = Math.min(255, Math.round(((color >> 8) & 255) * factor));
        int blue = Math.min(255, Math.round((color & 255) * factor));
        return (color & 0xff000000) | (red << 16) | (green << 8) | blue;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            lastX = event.getX();
            lastY = event.getY();
            return true;
        }
        if (action == MotionEvent.ACTION_POINTER_DOWN && event.getPointerCount() >= 2) {
            lastDistance = distance(event);
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (event.getPointerCount() >= 2) {
                float distance = distance(event);
                if (lastDistance > 0) zoom = clamp(zoom * distance / lastDistance, .55f, 2.6f);
                lastDistance = distance;
            } else {
                yaw -= (event.getX() - lastX) * .009f;
                pitch = clamp(pitch + (event.getY() - lastY) * .009f, -1.35f, 1.35f);
            }
            lastX = event.getX();
            lastY = event.getY();
            invalidate();
            return true;
        }
        if (action == MotionEvent.ACTION_POINTER_UP) {
            lastDistance = 0;
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            lastDistance = 0;
            return true;
        }
        return true;
    }

    private float distance(MotionEvent event) {
        float dx = event.getX(0) - event.getX(1), dy = event.getY(0) - event.getY(1);
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
