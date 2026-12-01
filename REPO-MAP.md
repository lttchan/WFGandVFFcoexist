# Repository map

This is a compact reference/evidence package, not the full WFG development repository.

- `README.md` — problem, tested configuration, and overall renderer path.
- `REPO-MAP.md` — this file.
- `STATUS.md` — what is and is not claimed.
- `TEST-ENVIRONMENT.md` — exact versions/hashes used for the test.
- `RENDERER-CARD.md` — the boundary-card data contract and handoff.
- `VVF-INTEROP.md` — Visual Fixes interaction and the tested coexistence division.
- `LLM-GUIDE.md` — reading order and trace for automated analysis.
- `PROVENANCE.md` — what is original WFG code versus derived evidence.
- `source/` — the final WFG Java implementation used during testing.
- `shader/` — the WFG-specific shader contract and the minimal shader behavior needed to understand the handoff; no complete copied Viewpoint/Vivid shader base.
- `evidence/` — sanitized runtime findings; no private filesystem paths or save data.
- `reference/` — derived Visual Fixes bytecode findings; no VVF binary is redistributed.

The public package intentionally does not include the WFG development repo, private installer scripts, Steam cache files, saves/world data, Viewpoint binaries, ZombieBuddy binaries, or the full raw Visual Fixes bytecode capture.

If Visual Fixes implements the behavior natively, the WFG-specific source/shader pieces are reference material rather than things that all need to survive in the final implementation.
