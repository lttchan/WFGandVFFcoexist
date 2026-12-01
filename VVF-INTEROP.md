# Visual Fixes interoperability

Visual Fixes and WFG were initially both touching the same renderer boundary-card mechanism. The important discovery is that the two systems are not independent at the GPU handoff.

## Model hook order

The observed Visual Fixes model hook path is:

    ModelHook.exit(recipe, packBind, flags)
      -> WallProps.align(recipe, packBind)
      -> Clipping.model(recipe, flags)

Wall-mounted alignment adjusts placement/SHIFT. It does not write the model clipping card.

Model clipping then has multiple paths, including GroupClip, FootprintClip, and the ordinary bounds path.

## Footprint card

For the tested north-facing oven case, Visual Fixes Model Clipping produced a five-value footprint card:

    FINAL_KEEP_VF sprite=appliances_cooking_01_3
    reason=footprint-card
    card=[1.0,2.0,7.0,7.99,len=5]

WFG deliberately preserves this five-value Visual Fixes footprint card rather than overwriting it.

That case was still visually wrong while Visual Fixes Model Clipping was enabled because the two clipping systems were competing at the same renderer handoff.

## The decisive before/after test

With Visual Fixes Model Clipping disabled, while Visual Fixes itself and wall-mounted prop alignment remained enabled, the same case became WFG-owned:

    FINAL_APPLIED sprite=appliances_cooking_01_3
    finalCard=[-1000000.0,1000000.0,-1000000.0,7.99,len=5]

and then:

    INSTANCE_CARD ... tag=0
    landed[minX,maxX,minZ,maxZ]=
    -1000000.0/t0,
    1000000.0/t0,
    -1000000.0/t0,
    7.989998/t0

The oven then clipped correctly against the south wall.

This was captured in the same runtime session before and after disabling only Visual Fixes Model Clipping, making it the strongest evidence for the final coexistence configuration. A compact sanitized excerpt is also in `evidence/05-before-after-excerpt.txt`.

## Why a native Visual Fixes implementation would be simpler

The WFG repository is deliberately showing the mechanism, not prescribing the final architecture.

If Visual Fixes implements the boundary behavior itself, it already owns the card producer, model-instance transfer, shader integration, and wall-mounted/model-class decisions. In that case, the likely result is substantially simpler:

- no separate WFG Java mod
- no WFG marker/tag convention
- no separate WFG shaderpack
- no second Recipe.Op.card finalizer
- no separate WFG instance-transfer hook

Instead, Visual Fixes could extend its existing model-clipping path to supply the PZ-derived boundary rectangle to the appropriate ordinary single-square models while leaving WallProps, GroupClip, FootprintClip, and other specialized paths intact.

That is a design direction, not a claim about the exact code change required.

## Division of responsibility

The tested configuration is therefore:

- Visual Fixes handles wall-mounted prop alignment.
- WFG handles ordinary single-square replacement-model wall clipping.
- Visual Fixes Model Clipping is OFF when the WFG shaderpack is active.

This is not a claim that the two independent model-clipping implementations can safely remain active together for every object class.

## WFG exclusions

WFG intentionally leaves these outside its ordinary clipping path:

- wall-mounted props
- native doors/windows
- wall/floor structural geometry
- objects carrying their own barrier geometry
- SpriteGrid/SpriteGridPos and multi-tile/group-like placements

These exclusions are important because many wall-mounted or structural objects are supposed to cross the wall plane.
