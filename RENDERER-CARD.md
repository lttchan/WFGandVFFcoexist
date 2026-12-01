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

## Data handoff

The important path is:

    Recipe.Op.card
      -> PackGather.end() finalization
      -> Cook$Cooker.models() instance records
      -> slots 10..13
      -> shader

Writing only Recipe.Op.card is insufficient because the Viewpoint model builder clears the four per-instance boundary slots while creating the final model-instance record.

WFG therefore performs the second handoff after `Cook$Cooker.models()` returns and copies the four boundary values into slots 10..13.

## Tagging

Viewpoint/Visual Fixes use low mantissa bits in the instance float values as a small ownership/type tag.

WFG stores a five-float card whose fifth value is `-4.0f`. Visual Fixes' tag calculation becomes:

    2 + ((int)card[4] >> 1)

which yields tag 0.

The WFG shader recognizes all-four-zero tags with non-zero bounds as a WFG-owned card. This avoids activating Visual Fixes' injected fragment clipping path against the same WFG geometry.

The values still carry their actual floating-point bounds after the low three bits are reserved for the tag.
