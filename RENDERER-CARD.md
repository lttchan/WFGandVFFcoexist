# Renderer boundary-card contract

The useful primitive is a four-value rectangle in the model-local X/Z frame:

    [minX, maxX, minZ, maxZ]

Project Zomboid provides the wall/barrier information. WFG turns that into the four renderer boundaries.

## Coordinate detail

`PackGather.place()` provides the tile center in the relevant mesh-local frame. The observed values are half-integers such as `(6.5, 3.5)`.

The tile boundary therefore comes from:

    cornerX = floor(placeX)
    cornerY = floor(placeY)

For a west wall, the maximum usable model-local X side is based on the tile's west edge. For an east wall, it is based on the east edge, and similarly for north/south in Z.

WFG uses a small 0.01 inset on finite barrier sides:

- west: `cornerX + 0.01`
- east: `cornerX + 0.99`
- north: `cornerY + 0.01`
- south: `cornerY + 0.99`

A side without a barrier is represented as an open bound of `+/-1000000.0`.

### Which PZ side supplies each boundary?

| Usable boundary | Barrier source |
| --- | --- |
| min X | current square west wall/barrier |
| max X | east neighbor square west wall/barrier |
| min Z | current square north wall/barrier |
| max Z | south neighbor square north wall/barrier |

WFG also treats physical `collideN/collideW` barriers as relevant when the square does not expose the opaque wall flag needed by the ordinary wall test. Native windows/doors are excluded from that lookup.

## Data handoff

The important path is:

    Recipe.Op.card
      -> PackGather.end() finalization
      -> Cook$Cooker.models() instance records
      -> slots 10..13
      -> shader

Writing only Recipe.Op.card is insufficient because the Viewpoint model builder clears the four per-instance boundary slots while creating the final model-instance record.

WFG therefore performs the second handoff after `Cook$Cooker.models()` returns and copies the four boundary values into slots 10..13.

At `Recipe.model` exit, WFG associates the candidate with the current last entry in `recipe.models`, which is the model operation just built in the tested Viewpoint path.

Before writing instance slots, WFG sorts the model operations by Viewpoint's model-OBJ-path ordering. This is necessary so each card lands on the same model instance that Viewpoint itself associates with that operation.

## Tagging

Viewpoint/Visual Fixes use low mantissa bits in the instance float values as a small ownership/type tag.

WFG stores a five-float card whose fifth value is `-4.0f`. Visual Fixes' tag calculation becomes:

    2 + ((int)card[4] >> 1)

which yields tag 0.

The WFG shader recognizes all-four-zero tags with non-zero bounds as a WFG-owned card. This avoids activating Visual Fixes' injected fragment clipping path against the same WFG geometry.

The values still carry their actual floating-point bounds after the low three bits are reserved for the tag.

## Shader-frame note

The WFG boundary card is expressed in the tile/model-local X/Z frame used for the wall rectangle. In the relevant Viewpoint vertex path, `v.pos.x/z` use the opposite sign convention, so the shader negates them before comparing against the card:

    vec2(-v.pos.x, -v.pos.z)

That negation is only a coordinate-frame conversion; it is not an extra spatial adjustment. The resulting X/Z values are then clamped to the four stored boundaries.
