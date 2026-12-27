package com.akashiic.vitagenesis.overworld.feature;


/** Where a block of 26.4 can stand ({@code canSurvive}) and what its neighbours do to it ({@code updateShape}). */
enum BlockRule {

    /** Stands anywhere and never changes, or only once the world runs. */
    NONE,
    VEGETATION {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return area.has(Traits.SUPPORTS_VEGETATION, pos.down());
        }
    },
    DRY_VEGETATION {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return area.has(Traits.SUPPORTS_DRY_VEGETATION, pos.down());
        }
    },
    LEAF_LITTER {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return area.has(Traits.STURDY_TOP, pos.down());
        }
    },
    MUSHROOM {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return area.has(Traits.STURDY_CENTER, pos.down());
        }
    },
    CACTUS_FLOWER {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return area.has(Traits.SUPPORT_OVERRIDE_CACTUS_FLOWER | Traits.STURDY_CENTER, pos.down());
        }
    },
    LILY_PAD {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            State below = area.get(pos.down());
            return below.has(Traits.WATER | Traits.SUPPORTS_LILY_PAD) && !area.has(FLUID, pos);
        }
    },
    SEAGRASS {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return standsOnSeaFloor(area, pos);
        }
    },
    SEA_PICKLE {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return area.has(Traits.ANY_TOP, pos.down());
        }
    },
    CARPET {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return !area.isAir(pos.down());
        }
    },
    SNOW {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            State below = area.get(pos.down());
            if (below.has(Traits.CANNOT_SUPPORT_SNOW_LAYER)) return false;
            return below.has(Traits.SUPPORT_OVERRIDE_SNOW_LAYER | Traits.COLLISION_TOP)
                || below.is(state) && below.is("layers", "8");
        }
    },
    DOUBLE_PLANT {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return state.is("half", "upper") ? isLowerHalf(state, area.get(pos.down()))
                : area.has(Traits.SUPPORTS_VEGETATION, pos.down());
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            return updateDoublePlant(state, area, pos, side, neighbour);
        }
    },
    TALL_SEAGRASS {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return state.is("half", "upper") ? isLowerHalf(state, area.get(pos.down()))
                : standsOnSeaFloor(area, pos) && area.has(Traits.WATER, pos);
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            return updateDoublePlant(state, area, pos, side, neighbour);
        }
    },
    PROPAGULE {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return state.isTrue("hanging") ? area.has(Traits.SUPPORTS_HANGING_MANGROVE_PROPAGULE, pos.up())
                : area.has(Traits.SUPPORTS_MANGROVE_PROPAGULE, pos.down());
        }
    },
    CORAL {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return area.has(Traits.STURDY_TOP, pos.down());
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            return side == Dir.DOWN && !this.survives(state, area, pos) ? State.AIR : state;
        }
    },
    WALL_FAN {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return isHeldFromBehind(state, area, pos);
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            return side.opposite() == Dir.of(state.get("facing")) && !this.survives(state, area, pos) ? State.AIR
                : state;
        }
    },
    SHELF_MUSHROOM {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return isHeldFromBehind(state, area, pos);
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            return WALL_FAN.update(state, area, pos, side, neighbour);
        }
    },
    COCOA {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return area.has(Traits.SUPPORTS_COCOA, pos.step(Dir.of(state.get("facing"))));
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            return side == Dir.of(state.get("facing")) && !this.survives(state, area, pos) ? State.AIR : state;
        }
    },
    CACTUS {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            for (Dir dir : Dir.HORIZONTAL) if (area.has(Traits.SOLID | Traits.LAVA, pos.step(dir))) return false;
            State below = area.get(pos.down());
            return (below.is(state) || below.has(Traits.SUPPORTS_CACTUS)) && !area.has(Traits.LIQUID, pos.up());
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            return state;
        }
    },
    SUGAR_CANE {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            State below = area.get(pos.down());
            if (below.is(state)) return true;
            if (!below.has(Traits.SUPPORTS_SUGAR_CANE)) return false;
            for (Dir dir : Dir.HORIZONTAL) {
                State beside = area.get(
                    pos.down()
                        .step(dir));
                if (beside.has(Traits.WATER) || beside.has(Traits.LIQUID) && !beside.has(Traits.LAVA)) return true;
            }
            return false;
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            return state;
        }
    },
    BAMBOO {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return area.has(Traits.SUPPORTS_BAMBOO, pos.down());
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            boolean older = side == Dir.UP && neighbour.is(state) && neighbour.is("age", "1") && state.is("age", "0");
            return older ? state.with("age", "1") : state;
        }
    },
    KELP {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return standsOnKelp(area, pos);
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            boolean covered = side == Dir.UP && isKelp(neighbour)
                || side == Dir.DOWN && this.survives(state, area, pos) && isKelp(area.get(pos.up()));
            return covered ? State.of("kelp_plant") : state;
        }
    },
    KELP_PLANT {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return standsOnKelp(area, pos);
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            if (side != Dir.UP || isKelp(neighbour)) return state;
            return State.of("kelp")
                .with(
                    "age",
                    Integer.toString(
                        area.random()
                            .nextInt(25)));
        }
    },
    HANGING_MOSS {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            State above = area.get(pos.up());
            return above.has(Traits.FULL_BOTTOM) || above.is(state);
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            return state.with(
                "tip",
                !area.get(pos.down())
                    .is(state));
        }
    },
    HUGE_MUSHROOM {

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            return neighbour.is(state) ? state.with(side.id, false) : state;
        }
    },
    VINE {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            return hasFace(Vines.update(state, area, pos));
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            if (side == Dir.DOWN) return state;
            State updated = Vines.update(state, area, pos);
            return hasFace(updated) ? updated : State.AIR;
        }

        private boolean hasFace(State state) {
            for (Dir dir : Dir.ALL) if (dir != Dir.DOWN && state.isTrue(dir.id)) return true;
            return false;
        }
    },
    MOSSY_CARPET {

        @Override
        boolean survives(State state, SurfaceArea area, Pos pos) {
            State below = area.get(pos.down());
            return state.isTrue("bottom") ? !below.isAir() : below.is(state) && below.isTrue("bottom");
        }

        @Override
        State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
            if (!this.survives(state, area, pos)) return State.AIR;
            State updated = MossyCarpet.update(state, area, pos, false);
            return MossyCarpet.hasFace(updated) ? updated : State.AIR;
        }
    };

    private static final long FLUID = Traits.WATER | Traits.LIQUID;

    /** Whether the block could stand at {@code pos}, whatever is there now. */
    boolean survives(State state, SurfaceArea area, Pos pos) {
        return true;
    }

    /** What becomes of the block when the one next to it, at {@code side}, has changed. */
    State update(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
        return this.survives(state, area, pos) ? state : State.AIR;
    }

    private static boolean standsOnSeaFloor(SurfaceArea area, Pos pos) {
        State below = area.get(pos.down());
        return below.has(Traits.STURDY_TOP) && !below.has(Traits.CANNOT_SUPPORT_SEAGRASS);
    }

    private static boolean standsOnKelp(SurfaceArea area, Pos pos) {
        State below = area.get(pos.down());
        return !below.has(Traits.CANNOT_SUPPORT_KELP) && (isKelp(below) || below.has(Traits.STURDY_TOP));
    }

    private static boolean isKelp(State state) {
        return state.kind.rule == KELP || state.kind.rule == KELP_PLANT;
    }

    private static boolean isHeldFromBehind(State state, SurfaceArea area, Pos pos) {
        Dir facing = Dir.of(state.get("facing"));
        return area.has(Traits.STURDY_SIDES, pos.step(facing.opposite()));
    }

    private static boolean isLowerHalf(State state, State below) {
        return below.is(state) && below.is("half", "lower");
    }

    private static State updateDoublePlant(State state, SurfaceArea area, Pos pos, Dir side, State neighbour) {
        boolean lower = state.is("half", "lower");
        boolean lostHalf = side == (lower ? Dir.UP : Dir.DOWN)
            && !(neighbour.is(state) && neighbour.is("half", lower ? "upper" : "lower"));
        if (lostHalf || lower && side == Dir.DOWN && !state.kind.rule.survives(state, area, pos)) return State.AIR;
        // DoublePlantBlock leaves the rest to VegetationBlock
        return state.kind.rule.survives(state, area, pos) ? state : State.AIR;
    }
}
