package io.github.sololearny.quietfeed;

import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsProvider;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsContract.Root;
import java.io.*;

/** A read-only root containing exactly one bundled, public document. */
public final class PresetProvider extends DocumentsProvider {
    static final String FILE = "quietfeed.json";
    private static final String DIR = "preset";
    private static final String[] ROOT_COLUMNS = {Root.COLUMN_ROOT_ID, Root.COLUMN_DOCUMENT_ID,
        Root.COLUMN_TITLE, Root.COLUMN_FLAGS, Root.COLUMN_ICON, Root.COLUMN_MIME_TYPES};
    private static final String[] DOC_COLUMNS = {Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE, Document.COLUMN_FLAGS, Document.COLUMN_SIZE};

    static byte[] readPreset(Context context) throws IOException {
        try (InputStream input = context.getAssets().open(FILE)) {
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            for (int n; (n = input.read(buf)) != -1;) data.write(buf, 0, n);
            return data.toByteArray();
        }
    }

    private byte[] content;
    @Override public boolean onCreate() {
        try {
            content = readPreset(getContext());
            return content.length > 0;
        } catch (IOException e) { return false; }
    }

    @Override public Cursor queryRoots(String[] projection) {
        MatrixCursor c = new MatrixCursor(projection == null ? ROOT_COLUMNS : projection);
        c.newRow().add(Root.COLUMN_ROOT_ID, DIR).add(Root.COLUMN_DOCUMENT_ID, DIR)
            .add(Root.COLUMN_TITLE, "QuietFeed").add(Root.COLUMN_FLAGS, Root.FLAG_LOCAL_ONLY)
            .add(Root.COLUMN_ICON, getContext().getApplicationInfo().icon)
            .add(Root.COLUMN_MIME_TYPES, "application/json");
        return c;
    }

    @Override public Cursor queryDocument(String id, String[] projection) throws FileNotFoundException {
        boolean dir = DIR.equals(id);
        if (!dir && !FILE.equals(id)) throw new FileNotFoundException();
        MatrixCursor c = new MatrixCursor(projection == null ? DOC_COLUMNS : projection);
        c.newRow().add(Document.COLUMN_DOCUMENT_ID, id)
            .add(Document.COLUMN_DISPLAY_NAME, dir ? "QuietFeed" : FILE)
            .add(Document.COLUMN_FLAGS, 0)
            .add(Document.COLUMN_MIME_TYPE, dir ? Document.MIME_TYPE_DIR : "application/json")
            .add(Document.COLUMN_SIZE, dir ? null : content.length);
        return c;
    }

    @Override public Cursor queryChildDocuments(String parent, String[] projection, String order)
            throws FileNotFoundException {
        if (!DIR.equals(parent)) throw new FileNotFoundException();
        return queryDocument(FILE, projection);
    }

    @Override public ParcelFileDescriptor openDocument(String id, String mode, CancellationSignal signal)
            throws FileNotFoundException {
        if (!FILE.equals(id) || !"r".equals(mode)) throw new FileNotFoundException();
        if (signal != null) signal.throwIfCanceled();
        try {
            ParcelFileDescriptor[] ends = ParcelFileDescriptor.createPipe();
            try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(ends[1])) {
                out.write(content); // Fixed 602-byte asset, smaller than PIPE_BUF.
            } catch (IOException e) { ends[0].close(); throw e; }
            return ends[0];
        } catch (IOException e) { throw new FileNotFoundException(); }
    }
}
