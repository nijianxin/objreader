package com.objreader;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

final class ObjModel {
    static final class Face {
        final int[] vertices;
        final int color;

        Face(int[] vertices, int color) {
            this.vertices = vertices;
            this.color = color;
        }
    }

    final float[][] vertices;
    final List<Face> faces;

    private ObjModel(float[][] vertices, List<Face> faces) {
        this.vertices = vertices;
        this.faces = faces;
    }

    static ObjModel parse(InputStream input) throws IOException {
        List<float[]> vertices = new ArrayList<>();
        List<Face> faces = new ArrayList<>();
        int material = 0;
        int lineNumber = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                String[] parts = trimmed.split("\\s+");
                if ("v".equals(parts[0]) && parts.length >= 4) {
                    vertices.add(new float[]{Float.parseFloat(parts[1]), Float.parseFloat(parts[2]), Float.parseFloat(parts[3])});
                } else if ("usemtl".equals(parts[0]) && parts.length > 1) {
                    material = Math.floorMod(parts[1].hashCode(), PALETTE.length);
                } else if ("f".equals(parts[0]) && parts.length >= 4) {
                    int[] polygon = new int[parts.length - 1];
                    for (int i = 1; i < parts.length; i++) {
                        String index = parts[i].split("/", -1)[0];
                        int parsed = Integer.parseInt(index);
                        int resolved = parsed > 0 ? parsed - 1 : vertices.size() + parsed;
                        if (resolved < 0 || resolved >= vertices.size()) {
                            throw new IOException("Invalid vertex index at line " + lineNumber + ".");
                        }
                        polygon[i - 1] = resolved;
                    }
                    for (int i = 1; i < polygon.length - 1; i++) {
                        faces.add(new Face(new int[]{polygon[0], polygon[i], polygon[i + 1]}, PALETTE[material]));
                    }
                }
            }
        } catch (NumberFormatException exception) {
            throw new IOException("Invalid number in OBJ file near line " + lineNumber + ".", exception);
        }
        if (vertices.isEmpty() || faces.isEmpty()) throw new IOException("No renderable faces were found.");

        float minX = Float.POSITIVE_INFINITY, minY = minX, minZ = minX;
        float maxX = Float.NEGATIVE_INFINITY, maxY = maxX, maxZ = maxX;
        for (float[] vertex : vertices) {
            minX = Math.min(minX, vertex[0]); maxX = Math.max(maxX, vertex[0]);
            minY = Math.min(minY, vertex[1]); maxY = Math.max(maxY, vertex[1]);
            minZ = Math.min(minZ, vertex[2]); maxZ = Math.max(maxZ, vertex[2]);
        }
        float centerX = (minX + maxX) / 2f, centerY = (minY + maxY) / 2f, centerZ = (minZ + maxZ) / 2f;
        float extent = Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ));
        float scale = extent == 0 ? 1f : 2f / extent;
        float[][] normalized = new float[vertices.size()][3];
        for (int i = 0; i < vertices.size(); i++) {
            float[] vertex = vertices.get(i);
            normalized[i] = new float[]{(vertex[0] - centerX) * scale, (vertex[1] - centerY) * scale, (vertex[2] - centerZ) * scale};
        }
        return new ObjModel(normalized, faces);
    }

    private static final int[] PALETTE = {
            0xff70e5ce, 0xff75a9ff, 0xffffc978, 0xffca8cff, 0xfff187a4, 0xff7dd9a0
    };
}
