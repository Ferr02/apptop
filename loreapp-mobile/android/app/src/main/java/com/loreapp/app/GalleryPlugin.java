package com.loreapp.app;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.util.Base64;

import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

import java.io.IOException;
import java.io.OutputStream;

/**
 * Saves a picture in the phone's gallery (Pictures/LoreApp): the camera app only hands its photo to us. The bytes are
 * written as they come, so the picture keeps its full size. Android 10 and later need no permission; older ones ask for
 * the storage permission the first time.
 */
@CapacitorPlugin(
    name = "Gallery",
    permissions = { @Permission(alias = "storage", strings = { Manifest.permission.WRITE_EXTERNAL_STORAGE }) }
)
public class GalleryPlugin extends Plugin {

    @PluginMethod
    public void save(PluginCall call) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && getPermissionState("storage") != PermissionState.GRANTED) {
            requestPermissionForAlias("storage", call, "afterPermission");
            return;
        }
        write(call);
    }

    @PermissionCallback
    private void afterPermission(PluginCall call) {
        if (getPermissionState("storage") == PermissionState.GRANTED) write(call);
        else call.reject("Storage permission denied");
    }

    private void write(PluginCall call) {
        String data = call.getString("data");
        String name = call.getString("name");
        if (data == null || name == null) {
            call.reject("data and name are required");
            return;
        }
        ContentResolver resolver = getContext().getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        values.put(MediaStore.Images.Media.MIME_TYPE, call.getString("mimeType", "image/jpeg"));
        values.put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LoreApp");
            values.put(MediaStore.Images.Media.IS_PENDING, 1);   // hidden from the gallery until it is whole
        }

        Uri uri = null;
        try {
            byte[] bytes = Base64.decode(data, Base64.DEFAULT);
            uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IOException("The gallery did not accept the picture");
            try (OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null) throw new IOException("The picture could not be opened");
                out.write(bytes);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues done = new ContentValues();
                done.put(MediaStore.Images.Media.IS_PENDING, 0);
                resolver.update(uri, done, null, null);
            }
            call.resolve();
        } catch (IOException | RuntimeException e) {
            if (uri != null) resolver.delete(uri, null, null);   // nothing half written
            call.reject("The picture could not be saved", e);
        }
    }
}
