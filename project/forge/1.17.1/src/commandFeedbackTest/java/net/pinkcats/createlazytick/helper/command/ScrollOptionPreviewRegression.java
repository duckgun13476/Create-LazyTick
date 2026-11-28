package net.pinkcats.createlazytick.helper.command;

import com.simibubi.create.foundation.tileEntity.behaviour.scrollvalue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.tileEntity.behaviour.scrollvalue.ScrollValueBehaviour;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import sun.misc.Unsafe;

/** Runs the compiled guard body against actual old Create fields, without starting Minecraft. */
public final class ScrollOptionPreviewRegression {
    private enum Option { FIRST, SECOND, THIRD }

    public static void main(String[] args) throws Exception {
        String original = "net/pinkcats/createlazytick/mixin/Create/ScrollOptionBehaviourGuardMixin";
        String harness = "net/pinkcats/createlazytick/helper/command/ScrollOptionGuardHarness";
        ClassWriter writer = new ClassWriter(0);
        ClassVisitor shape = new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public void visit(int version, int access, String name, String signature,
                              String superName, String[] interfaces) {
                super.visit(version, access & ~Opcodes.ACC_ABSTRACT, name, null,
                    "com/simibubi/create/foundation/tileEntity/behaviour/scrollvalue/ScrollOptionBehaviour", interfaces);
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor,
                                             String signature, String[] exceptions) {
                // Allocate without a constructor: no fake Minecraft world or business callbacks.
                return name.equals("<init>") ? null : super.visitMethod(access, name, descriptor, signature, exceptions);
            }
        };
        try (InputStream input = ScrollOptionPreviewRegression.class.getClassLoader().getResourceAsStream(original + ".class")) {
            if (input == null) throw new AssertionError("Compiled production guard missing");
            new ClassReader(input).accept(new ClassRemapper(shape, new SimpleRemapper(original, harness)), 0);
        }
        Class<?> type = new ClassLoader(ScrollOptionPreviewRegression.class.getClassLoader()) {
            Class<?> define() { return defineClass(harness.replace('/', '.'), writer.toByteArray(), 0, writer.toByteArray().length); }
        }.define();
        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Unsafe unsafe = (Unsafe) unsafeField.get(null);
        Object instance = unsafe.allocateInstance(type);
        Field options = ScrollOptionBehaviour.class.getDeclaredField("options");
        options.setAccessible(true);
        options.set(instance, Option.values());
        Method guard = type.getDeclaredMethod("createLazyTick$guardInvalidIndex", CallbackInfoReturnable.class);
        guard.setAccessible(true);
        ScrollValueBehaviour scroll = (ScrollValueBehaviour) instance;
        int[][] cases = {{0, 1, 1}, {2, 0, 0}, {1, 2, 2}, {2, -1, 0},
                         {0, 3, 2}, {1, Integer.MIN_VALUE, 0}, {0, Integer.MAX_VALUE, 2}};
        for (int[] test : cases) {
            scroll.value = test[0];
            scroll.scrollableValue = test[1];
            CallbackInfoReturnable<Enum> callback = new CallbackInfoReturnable<>("get", true);
            guard.invoke(instance, callback);
            if (!callback.isCancelled() || callback.getReturnValue() != Option.values()[test[2]]
                || scroll.scrollableValue != test[2] || scroll.value != test[0]) {
                throw new AssertionError("Preview/committed contract changed: committed=" + test[0] + ", preview=" + test[1]);
            }
        }
        System.out.println("Create0.4 scroll preview guard: " + cases.length + " compiled-body checks passed");
    }
}
