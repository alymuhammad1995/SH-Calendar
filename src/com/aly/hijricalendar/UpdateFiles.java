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

/**
 * Hands one downloaded file to the system installer.
 *
 * Android 7 and later refuse a file:// URI between apps, so the installer gets a content:// one
 * instead, and this is the smallest provider that can serve it: a single directory, read only,
 * nothing exported, and nothing reachable but the files the update flow put there. A path that
 * climbs out of that directory is refused rather than resolved.
 */
public final class UpdateFiles extends ContentProvider {

    /** The authority the manifest declares for this provider. */
    public static final String AUTHORITY = "com.aly.hijricalendar.updates";

    /** Where the downloaded APKs live, inside the app's own cache. */
    public static File folder(android.content.Context context) {
        File dir = new File(context.getCacheDir(), "updates");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    /** The content URI for one file in that folder. */
    public static Uri uriFor(String name) {
        return Uri.parse("content://" + AUTHORITY + "/" + name);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs,
                        String sortOrder) {
        File file = fileFor(uri);
        if (file == null) return null;
        String[] columns = projection != null ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor cursor = new MatrixCursor(columns, 1);
        Object[] row = new Object[columns.length];
        for (int i = 0; i < columns.length; i++) {
            if (OpenableColumns.SIZE.equals(columns[i])) row[i] = file.length();
            else row[i] = file.getName();
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = fileFor(uri);
        if (file == null) throw new FileNotFoundException(String.valueOf(uri));
        // the installer only ever reads it; a write mode is refused rather than obeyed
        if (mode != null && mode.indexOf('w') >= 0) throw new FileNotFoundException("read only");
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

    /** The file a URI names, or null when it is not one plain name inside the folder. */
    private File fileFor(Uri uri) {
        if (uri == null) return null;
        String name = uri.getLastPathSegment();
        if (name == null || name.length() == 0) return null;
        if (name.indexOf('/') >= 0 || name.indexOf("..") >= 0) return null;
        if (getContext() == null) return null;
        File file = new File(folder(getContext()), name);
        return file.isFile() ? file : null;
    }
}
