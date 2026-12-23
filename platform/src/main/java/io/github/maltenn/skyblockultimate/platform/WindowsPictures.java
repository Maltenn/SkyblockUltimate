package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.NativeImage;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.win32.StdCallLibrary;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Headless Windows. A message-only owner on the worker keeps the game window out of clipboard calls. */
final class WindowsPictures {
    private interface User extends StdCallLibrary {
        Pointer CreateWindowExW(int ex, WString type, WString name, int style, int x, int y, int w, int h,
                                Pointer parent, Pointer menu, Pointer instance, Pointer parameter);
        boolean DestroyWindow(Pointer window);
        boolean OpenClipboard(Pointer owner);
        boolean EmptyClipboard();
        Pointer SetClipboardData(int format, Pointer handle);
        boolean CloseClipboard();
    }

    private interface Kernel extends StdCallLibrary {
        Pointer GlobalAlloc(int flags, long size);
        Pointer GlobalLock(Pointer handle);
        boolean GlobalUnlock(Pointer handle);
        Pointer GlobalFree(Pointer handle);
    }

    private static final User USER = Native.load("user32", User.class);
    private static final Kernel MEMORY = Native.load("kernel32", Kernel.class);

    private WindowsPictures() {}

    static boolean copy(Path file) throws IOException {
        try (InputStream stream = Files.newInputStream(file); NativeImage image = NativeImage.read(stream)) {
            int width = image.getWidth();
            int height = image.getHeight();
            int size = Math.toIntExact(40L + 4L * width * height);
            Pointer handle = MEMORY.GlobalAlloc(2, size); // GMEM_MOVEABLE
            if (handle == null) throw new IOException();
            try {
                Pointer data = MEMORY.GlobalLock(handle);
                if (data == null) throw new IOException();
                try {
                    // BITMAPINFOHEADER, BI_RGB. Little-endian ARGB gives B,G,R,unused. Rows go bottom-up:
                    // some programs misread the negative height of a top-down picture.
                    data.clear(40);
                    data.setInt(0, 40);
                    data.setInt(4, width);
                    data.setInt(8, height);
                    data.setShort(12, (short) 1);
                    data.setShort(14, (short) 32);
                    int[] pixels = image.getPixels();
                    for (int row = 0; row < height; row++) {
                        data.write(40L + 4L * width * (height - 1 - row), pixels, row * width, width);
                    }
                } finally {
                    MEMORY.GlobalUnlock(handle);
                }
                if (!publish(handle)) return false;
                handle = null; // Windows owns the memory after SetClipboardData succeeds.
                return true;
            } finally {
                if (handle != null) MEMORY.GlobalFree(handle);
            }
        }
    }

    private static boolean publish(Pointer handle) throws IOException {
        Pointer owner = USER.CreateWindowExW(0, new WString("STATIC"), null, 0, 0, 0, 0, 0,
                Pointer.createConstant(-3), null, null, null); // HWND_MESSAGE
        if (owner == null) throw new IOException();
        try {
            if (!USER.OpenClipboard(owner)) return false;
            try {
                if (!USER.EmptyClipboard() || USER.SetClipboardData(8, handle) == null) throw new IOException();
                return true;
            } finally {
                USER.CloseClipboard();
            }
        } finally {
            USER.DestroyWindow(owner);
        }
    }
}
