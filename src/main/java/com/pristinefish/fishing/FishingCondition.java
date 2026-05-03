package com.pristinefish.fishing;

@FunctionalInterface
public interface FishingCondition {
    boolean test(FishingContext ctx);
}
