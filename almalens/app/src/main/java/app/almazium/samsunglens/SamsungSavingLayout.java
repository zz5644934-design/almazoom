package app.almazium.samsunglens;

import android.content.ContentValues;
import android.net.Uri;

import java.io.File;
import java.nio.file.Path;

import static de.robv.android.xposed.XposedHelpers.findClass;
import static de.robv.android.xposed.XposedHelpers.getObjectField;

enum SamsungSavingLayout {
    LEGACY("processor.postSaving.SavingInfoContainer", "resultFile", "realDraftImageFilePath", "contentValues"),
    FLAT("container.SavingInfoContainer", "c", null, "g"),
    NESTED("container.SavingInfoContainer$SavingInfo", "c", "d", "g");

    static final String MODULE = "com.samsung.android.camera.core2.processor.postSaving.module.";
    private static final String CORE = "com.samsung.android.camera.core2.";

    final String container;
    final String file;
    final String draft;
    final String values;

    SamsungSavingLayout(String container, String file, String draft, String values) {
        this.container = container;
        this.file = file;
        this.draft = draft;
        this.values = values;
    }

    static SamsungSavingLayout resolve(ClassLoader loader, Class<?> scanner) throws ReflectiveOperationException {
        SamsungSavingLayout layout = null;
        for (var method : scanner.getDeclaredMethods()) {
            if (!method.getName().equals("runModule") || method.getParameterCount() != 1
                    || method.isBridge() || method.getReturnType() != void.class) continue;
            String parameter = method.getParameterTypes()[0].getName();
            for (SamsungSavingLayout candidate : values()) {
                if (!parameter.equals(CORE + candidate.container)) continue;
                if (layout != null) throw new NoSuchMethodException("Ambiguous Samsung scan route");
                layout = candidate;
            }
        }
        if (layout == null) throw new NoSuchMethodException("Unknown Samsung scan route");
        Class<?> info = layout.infoClass(loader);
        requireField(info, layout.file, File.class);
        requireField(info, layout.values, ContentValues.class);
        if (layout.draft != null) requireField(info, layout.draft, Path.class);
        if (layout == NESTED) {
            info.getDeclaredField("a");
            requireField(info, "k", Uri.class);
        } else if (layout == FLAT) {
            requireField(info, "k", boolean.class);
        } else {
            requireField(info, "secMpUri", Uri.class);
        }
        return layout;
    }

    private static void requireField(Class<?> owner, String name, Class<?> type) throws NoSuchFieldException {
        if (owner.getDeclaredField(name).getType() != type) {
            throw new NoSuchFieldException(owner.getName() + "." + name + " must be " + type.getSimpleName());
        }
    }

    Class<?> infoClass(ClassLoader loader) {
        return findClass(CORE + container, loader);
    }

    boolean isMain(Object info) {
        return this != NESTED || getObjectField(info, "a") instanceof Enum<?> kind && kind.name().equals("MAIN");
    }
}
