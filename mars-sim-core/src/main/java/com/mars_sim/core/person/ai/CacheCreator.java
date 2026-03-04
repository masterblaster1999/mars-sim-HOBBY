package com.mars_sim.core.person.ai;

import com.mars_sim.core.data.Rating;
import com.mars_sim.core.time.MarsTime;
import com.mars_sim.core.tool.RandomUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class CacheCreator<T extends Rating> {

    private List<T> cache = new ArrayList<>();
    private double probability = 0;
    private String context;
    private MarsTime createdTime;
    private Optional<T> lastSelected = Optional.empty();

    public CacheCreator(String context, MarsTime createdTime) {
        this.context = context;
        if (createdTime != null) {
            this.createdTime = createdTime;
        }
    }

    public void put(T t) {
        T checked = Objects.requireNonNull(t, "entry");
        cache.add(checked);
        probability += checked.getScore().getScore();
    }

    public void add(List<T> t) {
        if (t == null) {
            return;
        }
        for(T tt : t) {
            if (tt != null && tt.getScore().getScore() > 0) {
                cache.add(tt);
                probability += tt.getScore().getScore();
            }
        }
    }
    
    public MarsTime getCreatedTime() {
        return createdTime;
    }

    public double getTotalProbability() {
        return probability;
    }

    public String getContext() {
        return context;
    }

    public List<T> getCache() {
        return cache;
    }

    public Optional<T> getLastSelected() {
        return lastSelected;
    }

    public T getRandomSelection() {
        if (cache.isEmpty()) {
            throw new IllegalStateException("Cannot select from an empty cache.");
        }

        T lastEntry = cache.get(cache.size() - 1);
        double randomDouble = getRandomDoubleBasedOnProbability();

        for (T entry : cache) {
            if (entry == null) {
                continue;
            }
            double probWeight = entry.getScore().getScore();
            if (randomDouble <= probWeight) {
                if (createdTime != null) {
                    lastSelected = Optional.of(entry);
                    cache.remove(entry);
                    probability -= probWeight;
                }
                return entry;
            }
            randomDouble -= probWeight;
            lastEntry = entry;
        }
        return lastEntry;
    }

    private double getRandomDoubleBasedOnProbability() {
        return RandomUtil.getRandomDouble(probability);
    }
}
