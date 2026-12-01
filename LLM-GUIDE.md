# LLM review guide

Use this repository as the public source of truth for the final tested state.

Read in this order:

1. `README.md`
2. `REPO-MAP.md`
3. `RENDERER-CARD.md`
4. `VVF-INTEROP.md`
5. `shader/WFG-SHADER-CONTRACT.txt`
6. `source/BoundaryClip.java`
6. `source/PackGatherBoundaryPatch.java`
7. `evidence/`
8. `reference/VVF-BYTECODE-FINDINGS.txt`

Do not infer final behavior from older WFG commits, private development branches, or unrelated Viewpoint experiments.

The core trace to follow is:

    PZ square/barriers
      -> WFG Java candidate
      -> Recipe.Op.card
      -> PackGather.end()
      -> Cook$Cooker instance slots 10..13
      -> shader tag/bounds decode
      -> vertex X/Z clamp

Then compare that with Visual Fixes:

    ModelHook
      -> WallProps.align
      -> Clipping.model
      -> card
      -> instance slots
      -> injected shader behavior

A useful review question is not "does WFG replace Visual Fixes?" It does not.

The intended design is narrower:

    wall-mounted alignment = Visual Fixes
    ordinary single-square model wall clipping = WFG experiment

The exact tested coexistence result is Visual Fixes ON, wall-mounted alignment ON, Visual Fixes Model Clipping OFF, WFG Java ON, WFG shader ON.

An LLM can use these files to trace why the data has to be produced in Java, preserved through Recipe.Op.card, copied into the final instance record, and interpreted by the shader.

If this behavior is implemented directly inside Visual Fixes, several WFG-specific pieces would likely disappear. A native implementation would not need a separate WFG mod, WFG marker/tag convention, separate WFG shaderpack, or the extra WFG card-finalization/instance-transfer machinery if Visual Fixes can extend its existing card and shader path directly. The important part to preserve is the renderer behavior and object-class exclusions, not the exact WFG architecture.
