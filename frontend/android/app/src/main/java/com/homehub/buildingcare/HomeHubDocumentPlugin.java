package com.homehub.buildingcare;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.webkit.MimeTypeMap;
import androidx.core.content.FileProvider;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;

@CapacitorPlugin(name = "HomeHubDocument")
public class HomeHubDocumentPlugin extends Plugin {

    @PluginMethod
    public void isPushConfigured(PluginCall call) {
        int resId = getContext().getResources().getIdentifier(
                "google_app_id",
                "string",
                getContext().getPackageName()
        );
        JSObject result = new JSObject();
        result.put("configured", resId != 0);
        call.resolve(result);
    }

    @PluginMethod
    public void openDocument(PluginCall call) {
        String rawUri = call.getString("uri");
        if (rawUri == null || rawUri.isBlank()) {
            call.reject("Thiếu đường dẫn tệp cần mở");
            return;
        }

        String mimeType = call.getString("mimeType");
        try {
            Uri parsed = Uri.parse(rawUri);
            File targetFile = parsed.getPath() != null ? new File(parsed.getPath()) : new File(rawUri);
            if (!targetFile.exists()) {
                call.reject("Tệp không tồn tại trên thiết bị");
                return;
            }

            if (mimeType == null || mimeType.isBlank() || "application/octet-stream".equalsIgnoreCase(mimeType)) {
                String ext = MimeTypeMap.getFileExtensionFromUrl(targetFile.getName());
                if (ext != null && !ext.isBlank()) {
                    String detected = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.toLowerCase());
                    if (detected != null) {
                        mimeType = detected;
                    }
                }
            }
            if (mimeType == null || mimeType.isBlank()) {
                mimeType = "application/pdf";
            }

            Uri contentUri = FileProvider.getUriForFile(
                    getContext(),
                    getContext().getPackageName() + ".fileprovider",
                    targetFile
            );

            Intent viewIntent = new Intent(Intent.ACTION_VIEW);
            viewIntent.setDataAndType(contentUri, mimeType);
            viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);

            getActivity().startActivity(viewIntent);
            JSObject result = new JSObject();
            result.put("opened", true);
            call.resolve(result);
        } catch (ActivityNotFoundException ex) {
            call.reject("NO_VIEWER_FOUND", "NO_VIEWER_FOUND");
        } catch (Exception ex) {
            call.reject(ex.getLocalizedMessage() != null ? ex.getLocalizedMessage() : "Không thể mở tài liệu");
        }
    }
}
