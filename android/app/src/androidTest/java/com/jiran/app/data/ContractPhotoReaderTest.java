package com.jiran.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.pdf.PdfRenderer;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Real text recognition on a tilted JPEG of every sample. Numbers and negations must match, as in the Worker. */
@RunWith(AndroidJUnit4.class)
public class ContractPhotoReaderTest {
    private static final Pattern EXACT = Pattern.compile("\\d+|\\b(?:not?|never|without)\\b");
    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();

    @Test
    public void everySampleIsReadFromAPhoto() throws Exception {
        List<String> wrong = new ArrayList<>();
        for (int number = 1; number <= 10; number++) {
            String name = String.format(Locale.ROOT, "agreement-%02d", number);
            String read = read(photo(name));
            for (String line : read.split("\n")) {
                Log.i("ContractPhoto", name + "|" + line); // Fictional samples only.
            }
            if (!exact(new String(asset(name + ".txt"), StandardCharsets.UTF_8)).equals(exact(read))) {
                wrong.add(name);
            }
        }
        assertEquals(Collections.emptyList(), wrong);
    }

    @Test
    public void aSidewaysPhotoIsTurnedFirst() throws Exception {
        File photo = photo("agreement-02");
        Bitmap upright = BitmapFactory.decodeFile(photo.getPath());
        Matrix left = new Matrix();
        left.setRotate(-90);
        try (FileOutputStream output = new FileOutputStream(photo)) {
            Bitmap.createBitmap(upright, 0, 0, upright.getWidth(), upright.getHeight(), left, true)
                    .compress(Bitmap.CompressFormat.JPEG, 80, output);
        }
        ExifInterface exif = new ExifInterface(photo.getPath());
        exif.setAttribute(ExifInterface.TAG_ORIENTATION, String.valueOf(ExifInterface.ORIENTATION_ROTATE_90));
        exif.saveAttributes();
        assertEquals(exact(new String(asset("agreement-02.txt"), StandardCharsets.UTF_8)), exact(read(photo)));
    }

    @Test
    public void aFileThatIsNoPhotoIsUnreadable() throws Exception {
        File file = new File(context.getCacheDir(), "no-photo.jpg");
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(new byte[] {1, 2, 3});
        }
        assertEquals("unreadable", read(file));
    }

    private static List<String> exact(String text) {
        String plain = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "").replaceAll("\\bo(?=\\d)", "0");
        return EXACT.matcher(plain).results().map(MatchResult::group).sorted()
                .collect(Collectors.toList());
    }

    private String read(File photo) throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        String[] result = new String[1];
        ContractPhotoReader.read(context, Uri.fromFile(photo), new ContractPhotoReader.Callback() {
            @Override
            public void read(String text) {
                result[0] = text;
                done.countDown();
            }

            @Override
            public void unreadable() {
                result[0] = "unreadable";
                done.countDown();
            }
        });
        assertTrue("No answer in time", done.await(60, TimeUnit.SECONDS));
        assertTrue(photo.delete());
        return result[0];
    }

    private File photo(String name) throws IOException {
        File pdf = new File(context.getCacheDir(), name + ".pdf");
        try (FileOutputStream output = new FileOutputStream(pdf)) {
            output.write(asset(name + ".pdf"));
        }
        Bitmap photo = Bitmap.createBitmap(1700, 2300, Bitmap.Config.ARGB_8888);
        try (ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY);
                PdfRenderer renderer = new PdfRenderer(descriptor); PdfRenderer.Page page = renderer.openPage(0)) {
            assertEquals("A photo shows one page", 1, renderer.getPageCount());
            Bitmap paper = Bitmap.createBitmap(page.getWidth() * 5 / 2, page.getHeight() * 5 / 2, Bitmap.Config.ARGB_8888);
            paper.eraseColor(Color.rgb(235, 232, 222));
            page.render(paper, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            Matrix tilt = new Matrix();
            tilt.postTranslate(100, 100);
            tilt.postRotate(1.5f);
            Canvas table = new Canvas(photo);
            table.drawColor(Color.rgb(120, 95, 70));
            table.drawBitmap(paper, tilt, null);
        }
        assertTrue(pdf.delete());
        File jpeg = new File(context.getCacheDir(), name + ".jpg");
        try (FileOutputStream output = new FileOutputStream(jpeg)) {
            photo.compress(Bitmap.CompressFormat.JPEG, 80, output);
        }
        return jpeg;
    }

    private static byte[] asset(String name) throws IOException {
        try (InputStream input = InstrumentationRegistry.getInstrumentation().getContext().getAssets().open(name)) {
            byte[] bytes = WorkerContractCheckRepository.readSample(input);
            assertTrue(name, bytes != null && bytes.length > 0);
            return bytes;
        }
    }
}
