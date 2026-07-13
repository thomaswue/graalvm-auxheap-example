package com.example.auxheap;

import com.oracle.svm.enterprise.core.auximage.AuxiliaryImage;
import com.oracle.svm.enterprise.core.auximage.AuxiliaryImageBuilder;
import com.oracle.svm.enterprise.core.auximage.AuxiliaryImageLoader;
import org.graalvm.nativeimage.hosted.Feature;
import org.graalvm.nativeimage.hosted.RuntimeReflection;

/** Makes the Oracle GraalVM auxiliary-heap implementation reachable in the executable. */
public final class AuxiliaryHeapNativeFeature implements Feature {

    @Override
    public void beforeAnalysis(BeforeAnalysisAccess access) {
        RuntimeReflection.register(
                AuxiliaryImage.class,
                AuxiliaryImageBuilder.class,
                AuxiliaryImageLoader.class);
        RuntimeReflection.register(AuxiliaryImage.class.getDeclaredMethods());
        RuntimeReflection.register(AuxiliaryImageBuilder.class.getDeclaredConstructors());
        RuntimeReflection.register(AuxiliaryImageBuilder.class.getDeclaredMethods());
        RuntimeReflection.register(AuxiliaryImageLoader.class.getDeclaredMethods());
    }
}
