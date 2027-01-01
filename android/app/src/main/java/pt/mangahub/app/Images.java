package pt.mangahub.app;

import java.io.ByteArrayOutputStream;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;

final class Images {

    static final int PAGE_WIDTH = 1080;
    static final int COVER_WIDTH = 480;

    // WebP e AVIF já são leves: só compensa reduzir as muito largas
    private static final float WORTH_RESIZING = 1.3f;
    private static final int QUALITY = 78;
    // O formato WebP não aceita imagens mais altas
    private static final int MAX_HEIGHT = 16_383;
    private static final long MAX_PIXELS = 40_000_000;

    private Images() {
    }

    // Devolve a imagem original quando não compensa reduzi-la.
    // Uma de cada vez, porque as páginas compridas gastam muita memória.
    static synchronized byte[] shrink(byte[] original, int maxWidth) {
        try {
            byte[] smaller = encode(original, maxWidth);
            return smaller != null && smaller.length < original.length
                    ? smaller : original;
        } catch (OutOfMemoryError e) {
            return original;
        }
    }

    private static byte[] encode(byte[] original, int maxWidth) {

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(original, 0, original.length, options);
        int width = options.outWidth;
        int height = options.outHeight;
        if (width <= 0 || height <= 0) {
            return null;
        }
        boolean light = type(original).equals("image/webp")
                || type(original).equals("image/avif");
        if (light && width < maxWidth * WORTH_RESIZING) {
            return null;
        }

        int newWidth = Math.min(width, maxWidth);
        int newHeight = Math.max(1, Math.round(height * (newWidth / (float) width)));
        if (newHeight > MAX_HEIGHT || (long) width * height > MAX_PIXELS) {
            return null;
        }

        options.inJustDecodeBounds = false;
        Bitmap bitmap = BitmapFactory.decodeByteArray(original, 0, original.length, options);
        if (bitmap == null) {
            return null;
        }
        if (newWidth < width) {
            Bitmap scaled = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true);
            bitmap.recycle();
            bitmap = scaled;
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        boolean done = bitmap.compress(webp(), QUALITY, output);
        bitmap.recycle();
        return done ? output.toByteArray() : null;
    }

    @SuppressWarnings("deprecation")
    private static Bitmap.CompressFormat webp() {
        return Build.VERSION.SDK_INT >= 30
                ? Bitmap.CompressFormat.WEBP_LOSSY : Bitmap.CompressFormat.WEBP;
    }

    static String type(byte[] image) {
        if (image.length < 12) {
            return "application/octet-stream";
        }
        if ((image[0] & 0xff) == 0xff && (image[1] & 0xff) == 0xd8) {
            return "image/jpeg";
        }
        if ((image[0] & 0xff) == 0x89 && image[1] == 'P') {
            return "image/png";
        }
        if (image[0] == 'G' && image[1] == 'I') {
            return "image/gif";
        }
        return image[8] == 'W' ? "image/webp" : "image/avif";
    }
}
