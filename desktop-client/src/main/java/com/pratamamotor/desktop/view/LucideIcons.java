package com.pratamamotor.desktop.view;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/**
 * Koleksi ikon vektor bersih bergaya Lucide (viewBox 24x24, stroke-width 1.75).
 */
public final class LucideIcons {

    private static final String D_HOME = "M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z M9 22V12h6v10";
    private static final String D_WRENCH = "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z";
    private static final String D_SHOPPING_CART = "M8 21a1 1 0 1 0 0-2 1 1 0 0 0 0 2z M19 21a1 1 0 1 0 0-2 1 1 0 0 0 0 2z M2.05 2.05h2l2.66 12.42a2 2 0 0 0 2 1.58h9.78a2 2 0 0 0 1.95-1.57l1.65-7.43H5.12";
    private static final String D_PACKAGE = "M16.5 9.4l-9-5.19 M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z M3.27 6.96L12 12.01l8.73-5.05 M12 22.08V12";
    private static final String D_USERS = "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M9 3a4 4 0 1 0 0 8 4 4 0 1 0 0-8z M22 21v-2a4 4 0 0 0-3-3.87 M16 3.13a4 4 0 0 1 0 7.75";
    private static final String D_FILE_TEXT = "M14.5 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7.5L14.5 2z M14 2v6h6 M16 13H8 M16 17H8 M10 9H8";
    private static final String D_REFRESH_CW = "M21 2v6h-6 M3 12a9 9 0 0 1 15-6.7L21 8 M3 22v-6h6 M21 12a9 9 0 0 1-15 6.7L3 16";
    private static final String D_PLUS = "M12 5v14 M5 12h14";
    private static final String D_SEARCH = "M11 3a8 8 0 1 0 0 16 8 8 0 1 0 0-16z M21 21l-4.35-4.35";
    private static final String D_PENCIL = "M17 3a2.85 2.83 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z M15 5l4 4";
    private static final String D_TRASH_2 = "M3 6h18 M19 6v14c0 1-1 2-2 2H7c-1 0-2-1-2-2V6 M8 6V4c0-1 1-2 2-2h4c1 0 2 1 2 2v2 M10 11v6 M14 11v6";
    private static final String D_HISTORY = "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8 M3 3v5h5 M12 7v5l4 2";
    private static final String D_WALLET = "M19 7V4a1 1 0 0 0-1-1H5a2 2 0 0 0 0 4h15a1 1 0 0 1 1 1v4h-3a2 2 0 0 0 0 4h3a1 1 0 0 0 1-1v-2a1 1 0 0 0-1-1 M3 5v14a2 2 0 0 0 2 2h15a1 1 0 0 0 1-1v-4";
    private static final String D_TRENDING_UP = "M22 7l-8.5 8.5-5-5L2 17 M16 7h6v6";
    private static final String D_CLOCK = "M12 2a10 10 0 1 0 0 20 10 10 0 1 0 0-20z M12 6v6l4 2";
    private static final String D_CHECK_CIRCLE = "M22 11.08V12a10 10 0 1 1-5.93-9.14 M22 4L12 14.01l-3-3";
    private static final String D_ALERT_TRIANGLE = "M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z M12 9v4 M12 17h.01";
    private static final String D_LOG_OUT = "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4 M16 17l5-5-5-5 M21 12H9";
    private static final String D_PRINTER = "M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2 M6 9V3h12v6 M6 14h12v8H6z";
    private static final String D_ARROW_RIGHT = "M5 12h14 M12 5l7 7-7 7";
    private static final String D_PLAY = "M6 3l14 9-14 9V3z";
    private static final String D_CHECK = "M20 6L9 17l-5-5";
    private static final String D_X_CIRCLE = "M12 2a10 10 0 1 0 0 20 10 10 0 1 0 0-20z M15 9l-6 6 M9 9l6 6";

    private LucideIcons() {
    }

    public static SVGPath svgPath(String pathData, Color strokeColor) {
        SVGPath path = new SVGPath();
        path.setContent(pathData);
        path.setFill(Color.TRANSPARENT);
        path.setStrokeWidth(1.75);
        path.setStrokeLineCap(StrokeLineCap.ROUND);
        path.setStrokeLineJoin(StrokeLineJoin.ROUND);
        if (strokeColor != null) {
            path.setStroke(strokeColor);
        } else {
            path.getStyleClass().add("lucide-icon");
        }
        return path;
    }

    public static Node icon(String pathData, double size, Color strokeColor) {
        Rectangle viewBoxAnchor = new Rectangle(24, 24, Color.TRANSPARENT);
        SVGPath path = svgPath(pathData, strokeColor);
        Group g = new Group(viewBoxAnchor, path);
        double scale = size / 24.0;
        g.setScaleX(scale);
        g.setScaleY(scale);

        StackPane box = new StackPane(g);
        box.setMinSize(size, size);
        box.setPrefSize(size, size);
        box.setMaxSize(size, size);
        box.setMouseTransparent(true);
        return box;
    }

    public static Node home(double size, Color c) { return icon(D_HOME, size, c); }
    public static Node wrench(double size, Color c) { return icon(D_WRENCH, size, c); }
    public static Node shoppingCart(double size, Color c) { return icon(D_SHOPPING_CART, size, c); }
    public static Node packageBox(double size, Color c) { return icon(D_PACKAGE, size, c); }
    public static Node users(double size, Color c) { return icon(D_USERS, size, c); }
    public static Node fileText(double size, Color c) { return icon(D_FILE_TEXT, size, c); }
    public static Node refreshCw(double size, Color c) { return icon(D_REFRESH_CW, size, c); }
    public static Node plus(double size, Color c) { return icon(D_PLUS, size, c); }
    public static Node search(double size, Color c) { return icon(D_SEARCH, size, c); }
    public static Node pencil(double size, Color c) { return icon(D_PENCIL, size, c); }
    public static Node trash2(double size, Color c) { return icon(D_TRASH_2, size, c); }
    public static Node history(double size, Color c) { return icon(D_HISTORY, size, c); }
    public static Node wallet(double size, Color c) { return icon(D_WALLET, size, c); }
    public static Node trendingUp(double size, Color c) { return icon(D_TRENDING_UP, size, c); }
    public static Node clock(double size, Color c) { return icon(D_CLOCK, size, c); }
    public static Node checkCircle(double size, Color c) { return icon(D_CHECK_CIRCLE, size, c); }
    public static Node alertTriangle(double size, Color c) { return icon(D_ALERT_TRIANGLE, size, c); }
    public static Node logOut(double size, Color c) { return icon(D_LOG_OUT, size, c); }
    public static Node printer(double size, Color c) { return icon(D_PRINTER, size, c); }
    public static Node arrowRight(double size, Color c) { return icon(D_ARROW_RIGHT, size, c); }
    public static Node play(double size, Color c) { return icon(D_PLAY, size, c); }
    public static Node check(double size, Color c) { return icon(D_CHECK, size, c); }
    public static Node xCircle(double size, Color c) { return icon(D_X_CIRCLE, size, c); }
}
