package com.marketdenetim.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.util.Base64;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

@CapacitorPlugin(name = "MlKitOcr")
public class MlKitOcrPlugin extends Plugin {
    @PluginMethod
    public void recognize(PluginCall call) {
        String dataUrl = call.getString("dataUrl");
        if (dataUrl == null || dataUrl.isEmpty()) {
            call.reject("Bos gorsel verisi");
            return;
        }
        try {
            String base64 = dataUrl.contains(",") ? dataUrl.substring(dataUrl.indexOf(",") + 1) : dataUrl;
            byte[] decoded = Base64.decode(base64, Base64.DEFAULT);
            Bitmap bitmap = BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
            if (bitmap == null) {
                call.reject("Gorsel cozulemedi");
                return;
            }
            InputImage image = InputImage.fromBitmap(bitmap, 0);
            TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            recognizer.process(image)
                .addOnSuccessListener(visionText -> {
                    JSObject ret = new JSObject();
                    ret.put("text", visionText.getText());
                    JSArray linesArr = new JSArray();
                    for (Text.TextBlock block : visionText.getTextBlocks()) {
                        for (Text.Line line : block.getLines()) {
                            Rect box = line.getBoundingBox();
                            JSObject obj = new JSObject();
                            obj.put("text", line.getText());
                            if (box != null) {
                                obj.put("left", box.left);
                                obj.put("top", box.top);
                                obj.put("right", box.right);
                                obj.put("bottom", box.bottom);
                                obj.put("width", box.width());
                                obj.put("height", box.height());
                            }
                            linesArr.put(obj);
                        }
                    }
                    ret.put("lines", linesArr);
                    call.resolve(ret);
                })
                .addOnFailureListener(e -> call.reject("ML Kit hata: " + e.getMessage()));
        } catch (Exception e) {
            call.reject("OCR islem hatasi: " + e.getMessage());
        }
    }
}
