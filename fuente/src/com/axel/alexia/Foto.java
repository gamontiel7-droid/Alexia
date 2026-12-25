package com.axel.alexia;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Size;
import android.view.Surface;

import java.nio.ByteBuffer;
import java.util.Arrays;

/** Toma una foto sin mostrar la camara. Solo la usa el sistema de emergencia. */
final class Foto {
    interface Lista { void es(byte[] jpeg); }
    private static volatile boolean ocupada;
    private final Lista fin;
    private final HandlerThread t = new HandlerThread("foto");
    private Handler h;
    private CameraDevice cam;
    private ImageReader lector;
    private SurfaceTexture vista;
    private Surface sup;
    private boolean cerrada;
    private Foto(Lista f) { fin = f; }

    /** Falso: no se pudo empezar (sin permiso, o la camara esta en uso). */
    @SuppressLint("MissingPermission")
    static boolean tomar(Context c, boolean frente, Lista l) {
        if (ocupada || !Telefono.tiene(c, Manifest.permission.CAMERA)) return false;
        final Foto f = new Foto(l);
        try {
            CameraManager m = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE);
            String cual = null;
            for (String x : m.getCameraIdList()) { Integer d = m.getCameraCharacteristics(x).get(CameraCharacteristics.LENS_FACING); if (d != null && d == (frente ? CameraCharacteristics.LENS_FACING_FRONT : CameraCharacteristics.LENS_FACING_BACK)) { cual = x; break; } }
            if (cual == null) return false;
            CameraCharacteristics k = m.getCameraCharacteristics(cual);
            Size s = medida(k.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP).getOutputSizes(ImageFormat.JPEG));
            Integer g = k.get(CameraCharacteristics.SENSOR_ORIENTATION);
            int giro = ((android.hardware.display.DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE)).getDisplay(0).getRotation() * 90;
            final int orienta = ((g == null ? 90 : g) + (frente ? giro : 360 - giro)) % 360;
            ocupada = true;
            f.t.start();
            f.h = new Handler(f.t.getLooper());
            f.lector = ImageReader.newInstance(s.getWidth(), s.getHeight(), ImageFormat.JPEG, 2);
            f.lector.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() { @Override public void onImageAvailable(ImageReader r) {
                byte[] b = null;
                Image i = null;
                try { i = r.acquireNextImage(); if (i != null) { ByteBuffer x = i.getPlanes()[0].getBuffer(); b = new byte[x.remaining()]; x.get(b); } } catch (RuntimeException e) { /* sin foto */ }
                finally { if (i != null) i.close(); }
                f.cerrar(b);
            } }, f.h);
            f.vista = new SurfaceTexture(0);
            f.vista.setDefaultBufferSize(640, 480);
            f.sup = new Surface(f.vista);
            m.openCamera(cual, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice d) { f.cam = d; if (f.cerrada) d.close(); else f.preparar(orienta); }
                @Override public void onDisconnected(CameraDevice d) { d.close(); f.cerrar(null); }
                @Override public void onError(CameraDevice d, int e) { d.close(); f.cerrar(null); }
            }, f.h);
            f.h.postDelayed(new Runnable() { @Override public void run() { f.cerrar(null); } }, 9000);
            return true;
        } catch (Exception e) { f.cerrar(null); return false; }
    }
    /** La mas grande que no pase de 1280 de ancho: se manda rapido con poca señal. */
    static Size medida(Size[] l) {
        Size r = null;
        for (Size s : l) if (s.getWidth() <= 1280 && s.getWidth() >= 480 && (r == null || s.getWidth() * s.getHeight() > r.getWidth() * r.getHeight())) r = s;
        if (r == null) { r = l[0]; for (Size s : l) if (s.getWidth() * s.getHeight() < r.getWidth() * r.getHeight()) r = s; }
        return r;
    }
    private void preparar(final int orienta) {
        try {
            cam.createCaptureSession(Arrays.asList(sup, lector.getSurface()), new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(final CameraCaptureSession s) {
                    try {
                        CaptureRequest.Builder q = cam.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                        q.addTarget(sup);
                        s.setRepeatingRequest(q.build(), null, h);
                        // Un segundo y medio para que la camara se acostumbre a la luz.
                        h.postDelayed(new Runnable() { @Override public void run() {
                            if (cerrada) return;
                            try {
                                CaptureRequest.Builder r = cam.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
                                r.addTarget(lector.getSurface());
                                r.set(CaptureRequest.JPEG_QUALITY, (byte) 60);
                                r.set(CaptureRequest.JPEG_ORIENTATION, orienta);
                                s.capture(r.build(), null, h);
                            } catch (Exception e) { cerrar(null); }
                        } }, 1500);
                    } catch (Exception e) { cerrar(null); }
                }
                @Override public void onConfigureFailed(CameraCaptureSession s) { cerrar(null); }
            }, h);
        } catch (Exception e) { cerrar(null); }
    }
    private synchronized void cerrar(byte[] b) {
        if (cerrada) return;
        cerrada = true;
        try { if (cam != null) cam.close(); } catch (RuntimeException e) { /* ya cerrada */ }
        if (lector != null) lector.close();
        if (sup != null) sup.release();
        if (vista != null) vista.release();
        t.quitSafely();
        ocupada = false;
        if (b != null) fin.es(b);
    }
}
