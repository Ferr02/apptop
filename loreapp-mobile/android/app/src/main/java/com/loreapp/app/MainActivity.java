package com.loreapp.app;

import android.os.Bundle;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(GalleryPlugin.class);   // ours: it must be registered before the bridge starts
        super.onCreate(savedInstanceState);
    }
}
