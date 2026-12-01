package com.wfg.boundaryclip;

// WFG_PATCH_API_IMPORT

@Patch(
    className = "viewpoint.world.PackGather",
    methodName = "begin",
    warmUp = true
)
final class PackGatherBeginBoundaryPatch {
    @Patch.OnEnter
    public static void enter() {
        BoundaryClip.beginGather();
    }
}

@Patch(
    className = "viewpoint.world.PackGather",
    methodName = "end",
    warmUp = true
)
final class PackGatherEndBoundaryPatch {
    @Patch.OnEnter
    public static void enter() {
        BoundaryClip.endGather();
    }
}

@Patch(
    className = "viewpoint.world.PackGather",
    methodName = "place",
    warmUp = true
)
public final class PackGatherBoundaryPatch {
    @Patch.OnEnter
    public static void enter(
        @Patch.Argument(0) Object object,
        @Patch.Argument(1) Object packBind,
        @Patch.Argument(2) Object sprite,
        @Patch.Argument(3) float argX,
        @Patch.Argument(4) float argY,
        @Patch.Argument(5) float argZ
    ) {
        BoundaryClip.enter(object, packBind, sprite, argX, argY, argZ);
    }

    @Patch.OnExit
    public static void exit() {
        BoundaryClip.exit();
    }
}

@Patch(
    className = "viewpoint.world.Recipe",
    methodName = "model",
    warmUp = true
)
final class RecipeModelBoundaryPatch {
    @Patch.OnExit
    public static void exit(
        @Patch.Argument(0) Object recipe,
        @Patch.Argument(1) Object packBind,
        @Patch.Argument(7) int flags
    ) {
        BoundaryClip.model(recipe, packBind, flags);
    }
}

@Patch(
    className = "viewpoint.world.Cook$Cooker",
    methodName = "models",
    warmUp = true
)
final class CookerModelInstancesBoundaryPatch {
    @Patch.OnExit
    public static void exit(
        @Patch.This Object cooker,
        @Patch.Argument(0) java.util.List<?> models
    ) {
        BoundaryClip.instances(cooker, models);
    }
}
