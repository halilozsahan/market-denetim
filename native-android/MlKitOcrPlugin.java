package com.marketdenetim.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.Base64;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@CapacitorPlugin(name = "MlKitOcr")
public class MlKitOcrPlugin extends Plugin {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private Bitmap resizeToMaxWidth(Bitmap src, int maxWidth) {
        if (src == null || src.getWidth() <= 0 || src.getHeight() <= 0) return src;
        if (src.getWidth() <= maxWidth) return src;
        float ratio = (float) maxWidth / (float) src.getWidth();
        int newW = maxWidth;
        int newH = Math.max(1, Math.round(src.getHeight() * ratio));
        return Bitmap.createScaledBitmap(src, newW, newH, true);
    }

    private Bitmap toHighContrastGray(Bitmap src) {
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint();
        ColorMatrix gray = new ColorMatrix();
        gray.setSaturation(0f);
        // Hafif kontrast artışı (parlak etiket yansımalarında büyük rakamları netleştirir)
        float c = 1.15f;
        float t = (-0.5f * c + 0.5f) * 255f;
        ColorMatrix contrast = new ColorMatrix(new float[]{
            c, 0, 0, 0, t,
            0, c, 0, 0, t,
            0, 0, c, 0, t,
            0, 0, 0, 1, 0
        });
        gray.postConcat(contrast);
        paint.setColorFilter(new ColorMatrixColorFilter(gray));
        canvas.drawBitmap(src, 0, 0, paint);
        return out;
    }

    private void appendLines(Text visionText, JSArray target, float offsetX, float offsetY, float scaleX, float scaleY, int passId) {
        if (visionText == null) return;
        for (Text.TextBlock block : visionText.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                Rect box = line.getBoundingBox();
                JSObject obj = new JSObject();
                obj.put("text", line.getText());
                obj.put("pass", passId);
                if (box != null) {
                    obj.put("left", Math.round((box.left + offsetX) * scaleX));
                    obj.put("top", Math.round((box.top + offsetY) * scaleY));
                    obj.put("right", Math.round((box.right + offsetX) * scaleX));
                    obj.put("bottom", Math.round((box.bottom + offsetY) * scaleY));
                    obj.put("width", Math.round(box.width() * scaleX));
                    obj.put("height", Math.round(box.height() * scaleY));
                }
                target.put(obj);
            }
        }
    }

    @PluginMethod
    public void recognize(PluginCall call) {
        String dataUrl = call.getString("dataUrl");
        if (dataUrl == null || dataUrl.isEmpty()) {
            call.reject("Bos gorsel verisi");
            return;
        }
        executor.execute(() -> {
            try {
                String base64 = dataUrl.contains(",") ? dataUrl.substring(dataUrl.indexOf(",") + 1) : dataUrl;
                byte[] decoded = Base64.decode(base64, Base64.DEFAULT);
                Bitmap original = BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
                if (original == null) {
                    call.reject("Gorsel cozulemedi");
                    return;
                }

                TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
                JSArray allLines = new JSArray();

                // Geçiş 1: Normal tam görsel (max 1600px) — ürün adı, tarih, birim fiyat, menşei
                Bitmap pass1Bmp = resizeToMaxWidth(original, 1600);
                float p1sx = (float) original.getWidth() / (float) pass1Bmp.getWidth();
                float p1sy = (float) original.getHeight() / (float) pass1Bmp.getHeight();
                Text res1 = Tasks.await(recognizer.process(InputImage.fromBitmap(pass1Bmp, 0)));
                appendLines(res1, allLines, 0f, 0f, p1sx, p1sy, 1);

                // Geçiş 2: Küçültülmüş + kontrastlı tam görsel (480px) — dev puntolu raf fiyatlarını (99, 149 vb.) yakalamak için
                Bitmap smallBmp = resizeToMaxWidth(original, 640);
                Bitmap pass2Bmp = toHighContrastGray(smallBmp);
                float p2sx = (float) original.getWidth() / (float) pass2Bmp.getWidth();
                float p2sy = (float) original.getHeight() / (float) pass2Bmp.getHeight();
                Text res2 = Tasks.await(recognizer.process(InputImage.fromBitmap(pass2Bmp, 0)));
                appendLines(res2, allLines, 0f, 0f, p2sx, p2sy, 2);

                // Geçiş 3: Sağ taraf (fiyat bölgesi) kırpılmış + küçültülmüş (380px) — kenardaki dev rakam + kuruş
                int cropX = Math.round(original.getWidth() * 0.30f);
                int cropY = Math.round(original.getHeight() * 0.15f);
                int cropW = Math.max(1, original.getWidth() - cropX);
                int cropH = Math.max(1, original.getHeight() - cropY);
                Bitmap rightCrop = Bitmap.createBitmap(original, cropX, cropY, cropW, cropH);
                Bitmap pass3Small = resizeToMaxWidth(rightCrop, 380);
                Bitmap pass3Bmp = toHighContrastGray(pass3Small);
                float p3sx = (float) cropW / (float) pass3Bmp.getWidth();
                float p3sy = (float) cropH / (float) pass3Bmp.getHeight();
                Text res3 = Tasks.await(recognizer.process(InputImage.fromBitmap(pass3Bmp, 0)));
                appendLines(res3, allLines, cropX / p3sx, cropY / p3sy, p3sx, p3sy, 3);

                StringBuilder fullText = new StringBuilder();
                if (res1 != null && res1.getText() != null) {
                    fullText.append(res1.getText().trim());
                }
                if (res2 != null && res2.getText() != null && !res2.getText().trim().isEmpty()) {
                    fullText.append("\n[BUYUK-FIYAT-TARAMA]\n").append(res2.getText().trim());
                }

                JSObject ret = new JSObject();
                ret.put("text", fullText.toString().trim());
                ret.put("lines", allLines);
                ret.put("pricePassText", (res2 != null ? res2.getText() : "") + "\n" + (res3 != null ? res3.getText() : ""));
                call.resolve(ret);
            } catch (Exception e) {
                call.reject("OCR islem hatasi: " + e.getMessage());
            }
        });
    }
}
