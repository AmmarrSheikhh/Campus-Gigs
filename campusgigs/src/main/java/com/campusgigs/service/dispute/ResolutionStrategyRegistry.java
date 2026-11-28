package com.campusgigs.service.dispute;

import java.util.LinkedHashMap;
import java.util.Map;

public class ResolutionStrategyRegistry {
    private final Map<String, ResolutionStrategy> strategies = new LinkedHashMap<>();

    public ResolutionStrategyRegistry() {
        register(new ReleaseStrategy());
        register(new RefundStrategy());
        register(new SplitStrategy());
    }
    public void register(ResolutionStrategy strategy) {
        strategies.put(strategy.typeCode(), strategy);
    }
    public ResolutionStrategy require(String code) {
        ResolutionStrategy strategy = strategies.get(code == null ? null : code.toUpperCase());
        if (strategy == null) throw new IllegalArgumentException("Unknown resolution strategy");
        return strategy;
    }
}
