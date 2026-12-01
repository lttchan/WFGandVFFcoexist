# Viewpoint / WFG / Visual Fixes Coexistence Reference

This repository is a small public reference package documenting a tested Project Zomboid Viewpoint replacement-model wall-clipping experiment.

WFG is the name of the user's experimental compatibility mod. It is not intended to be a maintained standalone mod. The purpose of this repository is to give Viewpoint Visual Fixes developers a clean, self-contained description of the renderer data path, the small Java/shader implementation used during testing, and the runtime evidence.

## Tested configuration

- Project Zomboid 42.22.2
- Viewpoint 0.1.7
- Viewpoint Visual Fixes 0.10.5
- Viewpoint Visual Fixes: ON
- Wall-mounted prop alignment: ON
- Viewpoint Visual Fixes Model Clipping: OFF
- WFG Boundary Clip Java mod: ON
- WFG Boundary Clip shaderpack: ON
- WFG_CLIP_CLAMP: 1

This configuration was tested with ordinary single-square replacement-model furniture, especially ovens placed against walls.

## Problem

Some Viewpoint replacement models are larger than their 1x1 Project Zomboid tile. A floor object such as an oven can therefore extend through a wall into the adjacent room.

Project Zomboid already knows where the tile's wall boundaries are. The experiment found that this information can be supplied to the Viewpoint model path as a four-value boundary rectangle:

    [minX, maxX, minZ, maxZ]

The shader can then constrain the model's local X/Z coordinates to that rectangle. With the clamp enabled, geometry beyond the wall is pushed onto the wall plane instead of simply being discarded, which keeps the far side visually solid.

## Renderer path

The final tested Java path is:

    PZ square + sprite
      -> BoundaryClip candidate
      -> Recipe.Op.card
      -> PackGather.end() finalization
      -> Cook$Cooker.models() instance transfer
      -> instance slots 10..13
      -> WFG shader decode
      -> local X/Z clamp

Important implementation details:

- PackGather.place supplies tile-center coordinates in the relevant mesh-local frame, so the tile corner is derived with floor(placeX) / floor(placeY).
- Boundary order is [minX, maxX, minZ, maxZ].
- At Recipe.model exit, WFG associates the candidate with the current last entry in Recipe.models in the tested Viewpoint path.
- Viewpoint's Cook$Cooker.models() clears the four boundary slots during model-instance construction, so writing Recipe.Op.card alone is insufficient.
- Before slot transfer, WFG sorts model operations by the same model-OBJ-path ordering used by Viewpoint.
- The final handoff copies the card into instance slots 10 through 13.
- The shader-specific behavior is documented separately in `shader/WFG-SHADER-CONTRACT.txt`, including the local-coordinate sign conversion used by the clamp.
- WFG uses a tag-0 ownership marker so Visual Fixes' injected model-clipping path does not treat WFG cards as an active Visual Fixes clipping card.

## Why Visual Fixes Model Clipping is OFF

Visual Fixes also uses the same Viewpoint boundary-card mechanism for model clipping.

The tested safe coexistence division of responsibility is:

- Visual Fixes handles wall-mounted prop alignment.
- WFG handles ordinary single-square replacement-model wall clipping.
- Visual Fixes Model Clipping is disabled while the WFG shaderpack is active.

This is intentional. Wall-mounted props such as lamps are a different class of object and may intentionally cross the wall plane. Applying the generic furniture clamp to them can distort them.

The repository contains the runtime evidence for the final north-facing oven test where disabling only Visual Fixes Model Clipping changed the card ownership and fixed the remaining bad orientation.

## What a native Visual Fixes implementation could simplify

WFG is an experiment showing the renderer behavior, not a recommendation that Visual Fixes should reproduce the same architecture.

If this behavior is merged directly into Visual Fixes, the implementation could likely be much simpler because Visual Fixes already owns the model-clipping path, instance-card transfer, shader integration, and object-class decisions. The WFG-specific Java bridge, tag marker, separate shaderpack, and duplicate card/instance handoff would likely no longer be necessary.

The important pieces to preserve are:

- the PZ-derived four-sided boundary rectangle
- the tile-center-to-tile-corner conversion
- the ordinary single-square object scope
- the exclusions for wall-mounted/structural/multi-tile/self-barrier cases
- the tested vertex clamp behavior

The exact native implementation is left to Visual Fixes.

## Scope

WFG is deliberately conservative. The tested implementation excludes or leaves alone:

- wall-mounted props
- native doors and windows
- structural wall/floor geometry
- objects that carry their own barrier geometry
- SpriteGrid / SpriteGridPos / multi-tile cases outside the tested single-square scope

This repository is not claiming that every Viewpoint model needs or should use the same clamp.

## How to read this repository

Start with README.md, then:

1. REPO-MAP.md
2. RENDERER-CARD.md
3. VVF-INTEROP.md
4. shader/WFG-SHADER-CONTRACT.txt
5. source/BoundaryClip.java
6. source/PackGatherBoundaryPatch.java
7. evidence/ files

For LLM-assisted review, see LLM-GUIDE.md.

## License

Original WFG material in this repository is released under the **0BSD license**. You may copy it, modify it, redistribute it, or incorporate it directly into Viewpoint Visual Fixes or another project, with or without a fee. **No attribution or credit is required.** See [LICENSE](LICENSE).

This permission applies to the original material in this repository, not third-party binaries, assets, trademarks, or code that may be referenced but is not included here. Those remain subject to their respective rights and licenses.

## Reference only

The code and evidence here are provided so the renderer behavior and compatibility problem can be inspected. This repository is not intended to be a supported standalone mod release.
