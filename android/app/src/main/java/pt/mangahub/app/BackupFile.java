package pt.mangahub.app;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

// Guarda a última cópia de segurança do computador num sítio que continua a
// existir depois de desinstalar a app: Transferências/MangaHub.
final class BackupFile {

    private static final String NAME = "mangahub-copia.zip";
    private static final String TYPE = "application/zip";

    private BackupFile() {
    }

    // Substitui a cópia anterior e devolve o endereço para a próxima vez
    static String write(Context context, String previous, byte[] content)
            throws IOException {

        if (Build.VERSION.SDK_INT < 29) {
            File file = new File(context.getExternalFilesDir(null), NAME);
            Store.write(file, content);
            return file.getPath();
        }

        ContentResolver resolver = context.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME, NAME);
        values.put(MediaStore.Downloads.MIME_TYPE, TYPE);
        values.put(MediaStore.Downloads.RELATIVE_PATH,
                Environment.DIRECTORY_DOWNLOADS + "/MangaHub");
        Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (uri == null) {
            throw new IOException("Sem acesso às Transferências");
        }

        try (OutputStream output = resolver.openOutputStream(uri)) {
            output.write(content);
        } catch (IOException | RuntimeException e) {
            resolver.delete(uri, null, null);
            throw new IOException("Não foi possível guardar a cópia", e);
        }

        // Só apaga a antiga depois de a nova estar completa
        if (previous != null) {
            try {
                resolver.delete(Uri.parse(previous), null, null);
            } catch (RuntimeException e) {
                // O utilizador já a apagou ou mudou de sítio
            }
        }
        return uri.toString();
    }
}
