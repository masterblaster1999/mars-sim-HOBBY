/*
 * Mars Simulation Project
 * CategoryKey.java
 * @date 2023-12-27
 * @author Barry Evans
 */
package com.mars_sim.ui.swing.tool.monitor;

import java.util.Objects;

import com.mars_sim.core.Unit;
import com.mars_sim.core.building.function.farming.Crop;
import com.mars_sim.core.food.Food;
import com.mars_sim.core.goods.Good;
import com.mars_sim.core.structure.Settlement;

/**
 * This represents the unique identifiers of a row in the CategoryTableModel.
 */
class CategoryKey<T> {
    private Settlement host;
    private T category;

    public CategoryKey(Settlement host, T category) {
        this.host = host;
        this.category = category;
    }

    public Settlement getSettlement() {
        return host;
    }
    public T getCategory() {
        return category;
    }
    
    public String getName() {
    	Object obj = ((Object) category);
    	if (obj instanceof Unit u)
    		return u.getName();
    	else if (obj instanceof Good g)
    		return g.getName();
    	else if (obj instanceof Food f)
    		return f.getName();
    	else if (obj instanceof Crop c)
    		return c.getName();
    	
    	return "";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof CategoryKey<?> other)) {
            return false;
        }
        return Objects.equals(host, other.host)
                && Objects.equals(category, other.category);
    }

    @Override
    public int hashCode() {
        return Objects.hash(host, category);
    }
}
