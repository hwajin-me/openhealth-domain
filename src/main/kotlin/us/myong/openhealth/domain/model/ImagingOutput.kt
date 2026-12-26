package us.myong.openhealth.domain.model

import java.math.BigDecimal

public enum class MeshFormat(
    public val code: String,
) {
    STL("stl"),
    OBJ("obj"),
    PLY("ply"),
    GLB("glb"),
}

public data class SegmentedRegion(
    public val structure: Coding,
    public val volumeMl: BigDecimal,
    public val side: BodyLaterality? = null,
) {
    init {
        require(structure.system != null && volumeMl.signum() >= 0)
    }
}

/** A generated file is referenced by the artifact. Its measurements are tied to a single source study. */
public sealed interface ImagingOutput {
    public val studyId: ImagingStudyId

    public data class Mesh(
        override val studyId: ImagingStudyId,
        public val format: MeshFormat,
        public val vertices: Long,
        public val faces: Long,
        public val bytes: Long,
    ) : ImagingOutput {
        init {
            require(vertices >= 3 && faces > 0 && bytes > 0)
        }
    }

    public data class Segmentation(
        override val studyId: ImagingStudyId,
        public val regions: ImmutableList<SegmentedRegion>,
    ) : ImagingOutput {
        init {
            require(regions.isNotEmpty())
            require(regions.distinctBy { Triple(it.structure.system, it.structure.code, it.side) }.size == regions.size)
        }
    }
}
