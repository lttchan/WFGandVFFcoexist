package com.wfg.boundaryclip;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class BoundaryClip {
    private static final String PACK_GATHER = "viewpoint.world.PackGather";
    private static final float EAST_WEST_INSET = 0.01f;
    private static final float NORTH_SOUTH_INSET = 0.01f;
    private static final float OPEN_BOUND = 1_000_000.0f;
    private static final ThreadLocal<Deque<Context>> CALLS =
        ThreadLocal.withInitial(ArrayDeque::new);
    private static final Set<String> WARNED =
        ConcurrentHashMap.newKeySet();
    private static final ThreadLocal<List<Candidate>> CANDIDATES =
        ThreadLocal.withInitial(ArrayList::new);

    private BoundaryClip() {}

    public static void enter(
        Object object, Object packBind, Object sprite,
        float placeX, float placeY, float placeZ
    ) {
        CALLS.get().push(new Context(object, placeX, placeY, placeZ));

        String name = spriteName(sprite != null ? sprite : spriteOf(object));
        if (isInterestingTestSprite(name)) {
            System.out.println(
                "[WFG BoundaryClip] ENTER sprite=" + name +
                " place=(" + placeX + "," + placeY + "," + placeZ + ")"
            );
        }
    }

    public static void exit() {
        Deque<Context> stack = CALLS.get();
        if (stack.isEmpty()) {
            WARNED.add("EXIT_EMPTY");
            System.out.println("[WFG BoundaryClip] EXIT_WITHOUT_ENTER");
            CALLS.remove();
            return;
        }

        Context context = stack.pop();
        if (isInterestingTestSprite(spriteName(spriteOf(context.object())))) {
            System.out.println(
                "[WFG BoundaryClip] EXIT sprite=" +
                spriteName(spriteOf(context.object()))
            );
        }

        if (stack.isEmpty()) CALLS.remove();
    }

    public static void model(Object recipe, Object packBind, int flags) {
        Deque<Context> stack = CALLS.get();
        if (stack.isEmpty()) {
            System.out.println("[WFG BoundaryClip] MODEL_NO_CONTEXT flags=" + flags);
            return;
        }

        Context context = stack.peek();
        String name = spriteName(spriteOf(context.object()));
        if (isInterestingTestSprite(name)) {
            System.out.println(
                "[WFG BoundaryClip] MODEL sprite=" + name +
                " flags=" + flags +
                " place=(" + context.placeX() + "," + context.placeY() + "," + context.placeZ() + ")"
            );
        }

        try {
            apply(context, recipe, flags);
        } catch (Throwable t) {
            warnOnce(
                "APPLY|" + name,
                "[WFG BoundaryClip] apply failed sprite=" +
                name + " error=" + t
            );
        }
    }

    public static void beginGather() {
        CANDIDATES.get().clear();
    }

    public static void endGather() {
        List<Candidate> candidates = CANDIDATES.get();
        try {
            int applied = 0;
            int vfKept = 0;

            for (Candidate candidate : candidates) {
                Object operation = candidate.operation();
                Field cardField = findField(operation, "card");
                Object existingCard = cardField.get(operation);

                // Five-value cards are Visual Fixes footprint cards. WFG does not
                // compete with the footprint path.
                if (existingCard instanceof float[] vfCard && vfCard.length == 5) {
                    vfKept++;
                    if (isInterestingTestSprite(candidate.spriteName())) {
                        System.out.println(
                            "[WFG BoundaryClip] FINAL_KEEP_VF sprite=" +
                            candidate.spriteName() +
                            " reason=footprint-card card=" + cardText(vfCard)
                        );
                    }
                    continue;
                }

                // By construction this candidate is non-grid/non-multitile, and
                // therefore cannot be a GroupClip result. A null or four-value
                // existing card is safe for WFG ownership.
                float[] finalCard = wfgCard(candidate.wfgCard());
                cardField.set(operation, finalCard);
                applied++;

                if (isInterestingTestSprite(candidate.spriteName())) {
                    System.out.println(
                        "[WFG BoundaryClip] FINAL_APPLIED sprite=" +
                        candidate.spriteName() +
                        " oldCard=" + cardText(existingCard) +
                        " finalCard=" + cardText(finalCard)
                    );
                }
            }

            if (!candidates.isEmpty()) {
                System.out.println(
                    "[WFG BoundaryClip] FINALIZE candidates=" + candidates.size() +
                    " applied=" + applied +
                    " vfFootprintKept=" + vfKept
                );
            }
        } catch (Throwable t) {
            warnOnce("FINALIZE", "[WFG BoundaryClip] finalization failed: " + t);
        } finally {
            CANDIDATES.remove();
        }
    }

    private static float[] wfgCard(float[] card) {
        return new float[] {
            card[0], card[1], card[2], card[3], WFG_MARKER
        };
    }

    private static boolean isWfgCard(float[] card) {
        return card != null &&
            card.length == 5 &&
            Float.floatToIntBits(card[4]) == Float.floatToIntBits(WFG_MARKER);
    }

    private static boolean isGridLikeSprite(Object sprite) {
        if (sprite == null) return false;
        try {
            Object grid = invokeNoArg(sprite, "getSpriteGrid");
            if (grid != null) return true;

            Object props = invokeNoArg(sprite, "getProperties");
            if (props == null) return false;

            Object gridPos = findMethod(props.getClass(), "get", String.class)
                .invoke(props, "SpriteGridPos");
            return gridPos != null && !String.valueOf(gridPos).isBlank();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void apply(Context context, Object recipe, int flags) throws Exception {
        Object object = context.object();
        Object sprite = spriteOf(object);
        if (object == null || sprite == null || recipe == null) {
            if (object != null && isInterestingTestSprite(spriteName(sprite))) {
                System.out.println("[WFG BoundaryClip] SKIP sprite=" + spriteName(sprite) + " reason=missing-object-sprite-recipe");
            }
            return;
        }
        String name = spriteName(sprite);

        // Match the reference model-path exclusions for ordinary, non-attached
        // single-square replacement models.
        if ((flags & 0x4000) != 0) {
            if (isInterestingTestSprite(name)) System.out.println("[WFG BoundaryClip] SKIP sprite=" + name + " reason=door-flag flags=" + flags);
            return;
        }
        if ((flags & 0x2) != 0) {
            if (isInterestingTestSprite(name)) System.out.println("[WFG BoundaryClip] SKIP sprite=" + name + " reason=attached-flag flags=" + flags);
            return;
        }

        Object square = invokeNoArg(object, "getSquare");
        if (square == null) {
            if (isInterestingTestSprite(name)) System.out.println("[WFG BoundaryClip] SKIP sprite=" + name + " reason=no-square");
            return;
        }

        if (isNativeWindowOrDoor(object)) {
            if (isInterestingTestSprite(name)) System.out.println("[WFG BoundaryClip] SKIP sprite=" + name + " reason=native-window-door");
            return;
        }

        if (hasFlag(sprite, "WallN") ||
            hasFlag(sprite, "WallW") ||
            hasFlag(sprite, "WallNW") ||
            hasFlag(sprite, "solidfloor")) {
            if (isInterestingTestSprite(name)) System.out.println("[WFG BoundaryClip] SKIP sprite=" + name + " reason=model-is-wall-or-solidfloor");
            return;
        }

        // Frames, fences and other thin barrier pieces ARE the wall plane.
        // Clipping them against their own square's barrier discards most of them.
        if (carriesBarrier(sprite)) {
            if (isInterestingTestSprite(name)) System.out.println("[WFG BoundaryClip] SKIP sprite=" + name + " reason=self-barrier");
            return;
        }

        // Wall-mounted props (lamps, posters, shelves...) are placed against the
        // wall on purpose; clipping/squashing them breaks them (hollow shades).
        if (isWallMounted(sprite)) {
            warnOnce("MOUNTED|" + name, "[WFG BoundaryClip] SKIP sprite=" + name + " reason=wall-mounted");
            return;
        }

        if (isGridLikeSprite(sprite)) {
            if (isInterestingTestSprite(name)) {
                System.out.println("[WFG BoundaryClip] SKIP sprite=" + name + " reason=grid-or-multitile");
            }
            return;
        }

        Object models = field(recipe, "models");
        if (!(models instanceof List<?> list) || list.isEmpty()) {
            if (isInterestingTestSprite(name)) System.out.println("[WFG BoundaryClip] SKIP sprite=" + name + " reason=no-recipe-models");
            return;
        }

        Object operation = list.get(list.size() - 1);
        if (operation == null) {
            if (isInterestingTestSprite(name)) System.out.println("[WFG BoundaryClip] SKIP sprite=" + name + " reason=no-last-operation");
            return;
        }

        float[] card = calculateCard(square, context.placeX(), context.placeY(), name);
        if (card == null) {
            if (isInterestingTestSprite(name)) System.out.println("[WFG BoundaryClip] SKIP sprite=" + name + " reason=no-barrier-card");
            return;
        }

        CANDIDATES.get().add(new Candidate(operation, card, name));

        if (isInterestingTestSprite(name)) {
            System.out.println(
                "[WFG BoundaryClip] CANDIDATE sprite=" + name +
                " world=" + squareText(square) +
                " place=(" + context.placeX() + "," + context.placeY() + ")" +
                " flags=" + flags +
                " candidateCard=" + cardText(card)
            );
        }
    }

    private static Object findCurrentOperation(List<?> models, int before) {
        if (models.isEmpty()) return null;
        if (before >= 0 && before < models.size() && models.size() == before + 1) {
            return models.get(before);
        }
        return models.get(models.size() - 1);
    }


    /**
     * Viewpoint's Cook$Cooker.models() builds 14-float model-instance records
     * and explicitly clears slots 10..13. The reference wall-clip implementation
     * copies Recipe.Op.card into those slots after that method returns. The WFG
     * shaderpack decodes the tagged values from the uPlantSlots buffer.
     */
    public static void instances(Object cooker, List<?> models) {
        if (cooker == null || models == null || models.isEmpty()) return;

        try {
            Object rawInstances = field(cooker, "instances");
            if (!(rawInstances instanceof float[] instances)) return;

            Object rawModelFloats = field(cooker, "modelFloats");
            if (!(rawModelFloats instanceof Number countValue)) return;
            int modelFloats = countValue.intValue();

            Object[] ordered = models.toArray();
            // This is the same comparator as Recipe.MODELS_ORDER:
            // Recipe.Op.model.obj.getPath().
            Arrays.sort(ordered, Comparator.comparing(BoundaryClip::modelPath));

            int written = 0;
            for (int slot = 0; slot < ordered.length; slot++) {
                Object operation = ordered[slot];
                Object rawCard = field(operation, "card");
                if (!(rawCard instanceof float[] card) || card.length < 4) continue;

                int base = slot * 14 + 10;
                if (base + 3 >= modelFloats || base + 3 >= instances.length) break;

                int tag = isWfgCard(card)
                    ? WFG_TAG
                    : card.length == 5
                        ? 2 + (((int) card[4]) >> 1)
                        : 1;

                for (int edge = 0; edge < 4; edge++) {
                    instances[base + edge] = tagBound(card[edge], tag);
                }
                written += 1;

                if (tag == WFG_TAG) {
                    // Read back what actually landed in the instance buffer, so the
                    // shader-side view (low 3 bits = tag, rest = bound) is visible.
                    StringBuilder landed = new StringBuilder();
                    for (int edge = 0; edge < 4; edge++) {
                        int bits = Float.floatToRawIntBits(instances[base + edge]);
                        landed.append(edge == 0 ? "" : ",")
                            .append(Float.intBitsToFloat(bits & ~7))
                            .append("/t").append(bits & 7);
                    }
                    System.out.println(
                        "[WFG BoundaryClip] INSTANCE_CARD slot=" + slot +
                        " base=" + base +
                        " model=" + modelPath(operation) +
                        " card=" + cardText(card) +
                        " tag=" + tag +
                        " landed[minX,maxX,minZ,maxZ]=" + landed
                    );
                }
            }

            if (written > 0) {
                System.out.println(
                    "[WFG BoundaryClip] INSTANCE_CARDS written=" + written +
                    " modelCount=" + ordered.length +
                    " modelFloats=" + modelFloats
                );
            }
        } catch (Throwable t) {
            warnOnce(
                "INSTANCE_TRANSFER",
                "[WFG BoundaryClip] instance-card transfer failed: " + t
            );
        }
    }

    /**
     * Marker stored in card[4] of WFG's final cards. Visual Fixes' slot writer derives
     * its tag as 2 + ((int) card[4] >> 1); -4 gives tag 0, so Visual Fixes' injected
     * shader code (bfOn = OR of the four tags & 7) sees "no card" and never discards
     * fragments of WFG-owned models. VF cards always have tag >= 1, so tag 0 with
     * non-zero bounds uniquely identifies a WFG card.
     */
    private static final float WFG_MARKER = -4.0f;

    /** Low-mantissa-bit tag on WFG cards (the pack requires all four slots == 0 and non-zero bounds). */
    private static final int WFG_TAG = 0;

    private static float tagBound(float value, int tag) {
        int bits = Float.floatToRawIntBits(value);
        bits = (bits & ~7) | (tag & 7);
        return Float.intBitsToFloat(bits);
    }

    private static String modelPath(Object operation) {
        try {
            Object model = field(operation, "model");
            Object file = field(model, "obj");
            Object path = invokeNoArg(file, "getPath");
            return String.valueOf(path);
        } catch (Throwable t) {
            throw new IllegalStateException("Cannot resolve Recipe.Op model path.", t);
        }
    }

    private static float[] calculateCard(Object square, float x, float y, String name) throws Exception {
        boolean west = barrier(square, false);
        boolean east = barrier(cell(square, 1, 0), false);
        boolean north = barrier(square, true);
        boolean south = barrier(cell(square, 0, 1), true);

        if (isInterestingTestSprite(name)) {
            System.out.println("[WFG BoundaryClip] BARRIERS sprite=" + name +
                " world=" + squareText(square) +
                " W=" + west + " E=" + east + " N=" + north + " S=" + south);
            debugSquare("W", square);
            debugSquare("E", cell(square, 1, 0));
            debugSquare("N", square);
            debugSquare("S", cell(square, 0, 1));
        }

        if (!west && !east && !north && !south) return null;

        // PackGather.place() hands us the tile CENTER in mesh-local space
        // (live logs: place=(7.5,5.5), (6.5,0.5), ...), not the tile corner.
        // The shader's vLocal is in that same mesh-local frame, so the wall
        // planes sit on the integer tile edges. The reference implementation
        // produced [6.0,7.0,3.01,4.0] for place=(6.5,3.5), i.e. floor(place).
        float cornerX = (float) Math.floor(x);
        float cornerY = (float) Math.floor(y);

        // Recipe.Op.card order is [minX, maxX, minZ, maxZ]. Keep sides
        // without barriers open.
        return new float[] {
            west ? cornerX + EAST_WEST_INSET : -OPEN_BOUND,
            east ? cornerX + 1.0f - EAST_WEST_INSET : OPEN_BOUND,
            north ? cornerY + NORTH_SOUTH_INSET : -OPEN_BOUND,
            south ? cornerY + 1.0f - NORTH_SOUTH_INSET : OPEN_BOUND
        };
    }

    private static void debugSquare(String label, Object square) {
        if (square == null) {
            System.out.println("[WFG BoundaryClip] DEBUG " + label + " square=null");
            return;
        }
        try {
            Object objects = invokeNoArg(square, "getObjects");
            if (!(objects instanceof List<?> list)) {
                System.out.println("[WFG BoundaryClip] DEBUG " + label + " world=" + squareText(square) + " objects=<non-list>");
                return;
            }
            if (list.isEmpty()) {
                System.out.println("[WFG BoundaryClip] DEBUG " + label + " world=" + squareText(square) + " objects=0");
                return;
            }
            int index = 0;
            for (Object object : list) {
                Object sprite = tryInvokeNoArg(object, "getSprite");
                String sn = spriteName(sprite);
                String flags = relevantFlags(sprite);
                System.out.println("[WFG BoundaryClip] DEBUG " + label +
                    " world=" + squareText(square) +
                    " object[" + index + "]=" + object.getClass().getName() +
                    " sprite=" + sn +
                    " relevantFlags=" + flags);
                index++;
            }
        } catch (Throwable t) {
            System.out.println("[WFG BoundaryClip] DEBUG " + label + " world=" + squareText(square) + " error=" + t);
        }
    }

    private static String relevantFlags(Object sprite) {
        if (sprite == null) return "<no-sprite>";
        StringBuilder out = new StringBuilder();
        String[] names = {
            "WallN","WallW","WallNW","WallNTrans","WallWTrans",
            "collideN","collideW",
            "doorN","doorW","DoorWallN","DoorWallW",
            "windowN","windowW","WindowN","WindowW",
            "transparentN","transparentW","solidfloor"
        };
        for (String flagName : names) {
            try {
                if (hasFlag(sprite, flagName)) {
                    if (out.length() > 0) out.append(',');
                    out.append(flagName);
                }
            } catch (Throwable ignored) {}
        }
        return out.length() == 0 ? "-" : out.toString();
    }

    private static boolean barrier(Object square, boolean north) throws Exception {
        if (square == null) return false;
        if (wall(square, north)) return true;
        if (hasFlagInSquare(square, north ? "WindowN" : "WindowW")) return true;

        // PZ's physical occupancy boundary is distinct from Viewpoint's
        // opaque/rendering wall boundary. A transparent or perforated wall
        // can still block placement/collision for a large world object.
        return physicalBarrier(square, north);
    }

    private static boolean physicalBarrier(Object square, boolean north) throws Exception {
        Object objects = invokeNoArg(square, "getObjects");
        if (!(objects instanceof List<?> list)) return false;

        String collisionFlag = north ? "collideN" : "collideW";
        for (Object object : list) {
            if (object == null || isNativeWindowOrDoor(object)) continue;
            Object sprite = tryInvokeNoArg(object, "getSprite");
            if (sprite != null && hasFlag(sprite, collisionFlag)) return true;
        }
        return false;
    }

    private static boolean wall(Object square, boolean north) throws Exception {
        Object objects = invokeNoArg(square, "getObjects");
        if (!(objects instanceof List<?> list)) return false;

        for (Object object : list) {
            if (object == null || isNativeWindowOrDoor(object)) continue;
            Object sprite = tryInvokeNoArg(object, "getSprite");
            if (sprite != null && solidWallPropertySet(sprite, north)) return true;
        }
        return false;
    }

    private static boolean solidWallPropertySet(Object sprite, boolean north) throws Exception {
        if (hasFlag(sprite, north ? "doorN" : "doorW")) return false;
        if (hasFlag(sprite, north ? "WindowN" : "WindowW")) return false;
        if (hasFlag(sprite, north ? "DoorWallN" : "DoorWallW")) return false;
        if (hasFlag(sprite, north ? "windowN" : "windowW")) return false;
        if (hasFlag(sprite, north ? "transparentN" : "transparentW")) return false;
        if (hasFlag(sprite, north ? "WallNTrans" : "WallWTrans")) return false;
        if (hasFlag(sprite, "WallNW")) return true;
        return hasFlag(sprite, north ? "WallN" : "WallW");
    }

    private static boolean isWallMounted(Object sprite) {
        String[] names = {"attachedN", "attachedS", "attachedE", "attachedW"};
        for (String n : names) {
            try {
                if (hasFlag(sprite, n)) return true;
            } catch (Throwable ignored) {}
        }
        return false;
    }

    private static boolean carriesBarrier(Object sprite) {
        String[] names = {
            "collideN", "collideW", "doorN", "doorW", "DoorWallN", "DoorWallW",
            "windowN", "windowW", "WindowN", "WindowW", "transparentN", "transparentW",
            "WallNTrans", "WallWTrans"
        };
        for (String n : names) {
            try {
                if (hasFlag(sprite, n)) return true;
            } catch (Throwable ignored) {}
        }
        return false;
    }

    private static boolean hasFlagInSquare(Object square, String flagName) throws Exception {
        Object objects = invokeNoArg(square, "getObjects");
        if (!(objects instanceof List<?> list)) return false;
        for (Object object : list) {
            Object sprite = tryInvokeNoArg(object, "getSprite");
            if (sprite != null && hasFlag(sprite, flagName)) return true;
        }
        return false;
    }

    private static boolean hasFlag(Object sprite, String flagName) throws Exception {
        Object props = invokeNoArg(sprite, "getProperties");
        if (props == null) return false;

        Class<?> flagClass =
            Class.forName("zombie.iso.SpriteDetails.IsoFlagType");
        Field flagField = flagClass.getDeclaredField(flagName);
        flagField.setAccessible(true);
        Object flag = flagField.get(null);

        Method has = findMethod(props.getClass(), "has", flagClass);
        Object result = has.invoke(props, flag);
        return result instanceof Boolean b && b;
    }

    private static boolean isNativeWindowOrDoor(Object object) {
        Class<?> type = object.getClass();
        while (type != null) {
            String name = type.getName();
            if (name.equals("zombie.iso.objects.IsoWindow") ||
                name.equals("zombie.iso.objects.IsoDoor")) {
                return true;
            }
            type = type.getSuperclass();
        }
        return false;
    }

    private static Object cell(Object square, int dx, int dy) throws Exception {
        if (square == null) return null;

        Object cell = tryInvokeNoArg(square, "getCell");
        if (cell != null) {
            int x = intField(square, "x") + dx;
            int y = intField(square, "y") + dy;
            int z = intField(square, "z");
            try {
                Method getGridSquare = findMethod(
                    cell.getClass(), "getGridSquare",
                    int.class, int.class, int.class
                );
                return getGridSquare.invoke(cell, x, y, z);
            } catch (NoSuchMethodException ignored) {}
        }

        Object current = square;
        for (int i = 0; i < Math.abs(dx) && current != null; i++) {
            current = invokeNoArg(
                current,
                dx < 0 ? "getAdjacentSquareW" : "getAdjacentSquareE"
            );
        }
        for (int i = 0; i < Math.abs(dy) && current != null; i++) {
            current = invokeNoArg(
                current,
                dy < 0 ? "getAdjacentSquareN" : "getAdjacentSquareS"
            );
        }
        return current;
    }

    private static boolean isInterestingTestSprite(String spriteName) {
        return spriteName != null &&
            (spriteName.startsWith("appliances_cooking_01_") ||
             spriteName.startsWith("fixtures_sinks_01_"));
    }

    private static String cardText(Object value) {
        if (!(value instanceof float[] card)) return String.valueOf(value);
        return "[" +
            (card.length > 0 ? card[0] : "") + "," +
            (card.length > 1 ? card[1] : "") + "," +
            (card.length > 2 ? card[2] : "") + "," +
            (card.length > 3 ? card[3] : "") +
            (card.length > 4 ? ",len=" + card.length : "") +
            "]";
    }

    private static String spriteName(Object sprite) {
        if (sprite == null) return "null";
        try {
            Object name = field(sprite, "name");
            return name == null ? sprite.getClass().getName() : String.valueOf(name);
        } catch (Throwable ignored) {
            return sprite.getClass().getName();
        }
    }

    private static String squareText(Object square) {
        if (square == null) return "(null)";
        try {
            return "(" +
                intField(square, "x") + "," +
                intField(square, "y") + "," +
                intField(square, "z") + ")";
        } catch (Throwable ignored) {
            return "(unknown)";
        }
    }

    private static Object field(Object target, String name)
        throws ReflectiveOperationException {
        return findField(target, name).get(target);
    }

    private static int intField(Object target, String name)
        throws ReflectiveOperationException {
        Object value = field(target, name);
        if (value instanceof Number number) return number.intValue();
        throw new IllegalStateException(name + " is not numeric.");
    }

    private static Field findField(Object target, String name)
        throws ReflectiveOperationException {
        return findDeclaredField(target.getClass(), name);
    }

    private static Field findDeclaredField(Class<?> type, String name)
        throws ReflectiveOperationException {
        Class<?> current = type;
        while (current != null) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }

    private static Method findMethod(
        Class<?> type, String name, Class<?>... parameterTypes
    ) throws NoSuchMethodException {
        Class<?> current = type;
        while (current != null) {
            try {
                Method method = current.getDeclaredMethod(name, parameterTypes);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchMethodException(type.getName() + "." + name);
    }

    private static Object invokeNoArg(Object target, String name)
        throws ReflectiveOperationException {
        return findMethod(target.getClass(), name).invoke(target);
    }

    private static Object tryInvokeNoArg(Object target, String name) {
        if (target == null) return null;
        try {
            return invokeNoArg(target, name);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void warnOnce(String key, String message) {
        if (WARNED.add(key)) System.out.println(message);
    }

    private static Object spriteOf(Object object) {
        return tryInvokeNoArg(object, "getSprite");
    }

    private record Candidate(
        Object operation,
        float[] wfgCard,
        String spriteName
    ) {}

    private record Context(
        Object object, float placeX, float placeY, float placeZ
    ) {}
}
