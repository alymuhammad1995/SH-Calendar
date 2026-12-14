package com.aly.hijricalendar;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/**
 * Hands one drawn card to whichever app he shares it with.
 *
 * Android has refused file:// links since 7.0, so the picture has to be handed over as a content
 * URI from a provider of our own. This one serves exactly one folder, the app's own cache, and it
 * serves it read only: the name in the URI is checked against that folder, so a link can never
 * reach anything else on the phone.
 */
public class ShareFiles extends ContentProvider {

    public static final String AUTHORITY = "com.aly.hijricalendar.share";
    private static final String FOLDER = "shared";

    /** The folder a card is written to before it is shared. */
    public static File folder(android.content.Context context) {
        File dir = new File(context.getCacheDir(), FOLDER);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static Uri uriFor(File file) {
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(file.getName()).build();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    private File resolve(Uri uri) {
        if (uri == null || getContext() == null) return null;
        String name = uri.getLastPathSegment();
        if (name == null || name.length() == 0 || name.indexOf('/') >= 0 || name.indexOf("..") >= 0) {
            return null;
        }
        File dir = folder(getContext());
        File file = new File(dir, name);
        try {
            if (!file.getCanonicalPath().startsWith(dir.getCanonicalPath() + File.separator)) return null;
        } catch (IOException error) {
            return null;
        }
        return file;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sort) {
        File file = resolve(uri);
        if (file == null || !file.isFile()) return null;
        String[] columns = projection != null ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor cursor = new MatrixCursor(columns, 1);
        Object[] row = new Object[columns.length];
        for (int i = 0; i < columns.length; i++) {
            row[i] = OpenableColumns.SIZE.equals(columns[i]) ? (Object) file.length() : file.getName();
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return "image/png";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = resolve(uri);
        if (file == null || !file.isFile()) throw new FileNotFoundException(String.valueOf(uri));
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
