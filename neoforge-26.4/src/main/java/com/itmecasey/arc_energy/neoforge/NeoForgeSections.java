package com.itmecasey.arc_energy.neoforge;

/** MC 26.4 switched section geometry baking from VertexConsumer to BakedQuad-only SectionBufferBuilder; use StructureRenderer fallback. */
public final class NeoForgeSections {
    private NeoForgeSections() {
    }

    public static void install() {
        // StructureRenderer.sectionBaked remains false on 26.4.
    }
}
