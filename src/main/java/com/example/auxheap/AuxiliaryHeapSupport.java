package com.example.auxheap;

import com.oracle.svm.enterprise.core.auximage.AuxiliaryImage;
import com.oracle.svm.enterprise.core.auximage.AuxiliaryImageBuilder;
import com.oracle.svm.enterprise.core.auximage.AuxiliaryImageLoader;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.graalvm.nativeimage.ImageInfo;

@Singleton
public final class AuxiliaryHeapSupport {

    public boolean isNativeImage() {
        return ImageInfo.inImageRuntimeCode();
    }

    public boolean hasLoadedImage() {
        return isNativeImage() && AuxiliaryImageLoader.hasLoaded();
    }

    public <T> Optional<T> lookup(Class<T> key) {
        if (!hasLoadedImage()) {
            return Optional.empty();
        }
        AuxiliaryImage image = AuxiliaryImageLoader.getLoaded();
        return image.contains(key) ? Optional.of(image.lookup(key)) : Optional.empty();
    }

    public <T> long store(Class<T> key, T value, Path output) throws IOException {
        if (!isNativeImage()) {
            throw new IllegalStateException("Auxiliary heaps can only be created by the native executable");
        }

        AuxiliaryImageBuilder builder = new AuxiliaryImageBuilder();
        builder.add(key, value);
        ByteBuffer image = builder.persist();
        byte[] bytes = new byte[image.remaining()];
        image.get(bytes);

        Path absoluteOutput = output.toAbsolutePath().normalize();
        Path parent = absoluteOutput.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(absoluteOutput, bytes);
        return bytes.length;
    }
}
