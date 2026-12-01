# Provenance

## Original WFG material

The Java files under `source/` are copied from the final WFG `main` implementation used for the tested runtime:

- `BoundaryClip.java`
- `PackGatherBoundaryPatch.java`
- `mod.info`

The code is published here because it is the user's own experimental implementation and is being provided for inspection by the Viewpoint / Visual Fixes author.

## Derived evidence

Files under `evidence/` are sanitized notes derived from local runtime logs. They intentionally omit private Windows paths, account names, save identifiers, and unrelated debug noise.

## Visual Fixes findings

`reference/VVF-BYTECODE-FINDINGS.txt` contains derived observations from inspection of the installed Visual Fixes bytecode.

The Visual Fixes JAR itself is not redistributed here.

## Not included

This package intentionally does not redistribute:

- Viewpoint JARs
- ZombieBuddy JAR/DLLs
- Visual Fixes JARs
- private installer scripts
- Steam cache/workshop data
- save/world data
- the complete raw Visual Fixes bytecode dump

Check the respective project licenses before reusing third-party code or assets.
