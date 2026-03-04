package org.mars_sim.javafx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.junit.jupiter.api.Test;

import javafx.geometry.Insets;
import javafx.scene.layout.Region;

class GroupLayoutPaneRegressionTest {

    private static final double EPSILON = 0.0001;

    @Test
    void sizeCalculationsRespectAxisAndInsets() {
        GroupLayoutPane pane = new GroupLayoutPane();
        pane.setPadding(new Insets(3, 4, 5, 6));

        Region first = fixedRegion(10, 20, 30, 30, 40, 50);
        Region second = fixedRegion(11, 21, 31, 31, 41, 51);
        pane.getChildren().addAll(first, second);

        pane.setHorizontalGroup(pane.createSequentialGroup()
                                    .addNode(first)
                                    .addGap(5, 7, 9)
                                    .addNode(second));
        pane.setVerticalGroup(pane.createParallelGroup()
                                  .addNode(first)
                                  .addNode(second));

        assertEquals(36.0, pane.minWidth(-1), EPSILON);
        assertEquals(58.0, pane.prefWidth(-1), EPSILON);
        assertEquals(80.0, pane.maxWidth(-1), EPSILON);

        assertEquals(39.0, pane.minHeight(-1), EPSILON);
        assertEquals(49.0, pane.prefHeight(-1), EPSILON);
        assertEquals(58.0, pane.maxHeight(-1), EPSILON);
    }

    @Test
    void layoutRespectsInsetsForSequentialAndParallelGroups() {
        GroupLayoutPane pane = new GroupLayoutPane();
        pane.setPadding(new Insets(10, 20, 30, 40));

        Region first = fixedRegion(100, 100, 100, 40, 40, 40);
        Region second = fixedRegion(60, 60, 60, 40, 40, 40);
        pane.getChildren().addAll(first, second);

        pane.setHorizontalGroup(pane.createSequentialGroup()
                                    .addNode(first)
                                    .addGap(20)
                                    .addNode(second));
        pane.setVerticalGroup(pane.createParallelGroup()
                                  .addNode(first)
                                  .addNode(second));

        pane.resize(240, 80);
        pane.layout();

        assertEquals(40.0, first.getLayoutX(), EPSILON);
        assertEquals(10.0, first.getLayoutY(), EPSILON);
        assertEquals(100.0, first.getWidth(), EPSILON);
        assertEquals(40.0, first.getHeight(), EPSILON);

        assertEquals(160.0, second.getLayoutX(), EPSILON);
        assertEquals(10.0, second.getLayoutY(), EPSILON);
        assertEquals(60.0, second.getWidth(), EPSILON);
        assertEquals(40.0, second.getHeight(), EPSILON);
    }

    @Test
    void glueSplitsRemainingSpaceEvenlyDuringLayout() {
        GroupLayoutPane pane = new GroupLayoutPane();

        Region first = fixedRegion(20, 20, 20, 10, 10, 10);
        Region second = fixedRegion(20, 20, 20, 10, 10, 10);
        Region third = fixedRegion(20, 20, 20, 10, 10, 10);
        pane.getChildren().addAll(first, second, third);

        pane.setHorizontalGroup(pane.createSequentialGroup()
                                    .addNode(first)
                                    .addGlue()
                                    .addNode(second)
                                    .addGlue()
                                    .addNode(third));
        pane.setVerticalGroup(pane.createParallelGroup()
                                  .addNode(first)
                                  .addNode(second)
                                  .addNode(third));

        pane.resize(120, 10);
        pane.layout();

        assertEquals(0.0, first.getLayoutX(), EPSILON);
        assertEquals(50.0, second.getLayoutX(), EPSILON);
        assertEquals(100.0, third.getLayoutX(), EPSILON);

        assertEquals(20.0, first.getWidth(), EPSILON);
        assertEquals(20.0, second.getWidth(), EPSILON);
        assertEquals(20.0, third.getWidth(), EPSILON);
    }

    @Test
    void glueContributesToMaxWidthButNotMinOrPrefWidth() {
        GroupLayoutPane pane = new GroupLayoutPane();

        Region first = fixedRegion(30, 30, 30, 10, 10, 10);
        Region second = fixedRegion(40, 40, 40, 10, 10, 10);
        pane.getChildren().addAll(first, second);

        pane.setHorizontalGroup(pane.createSequentialGroup()
                                    .addNode(first)
                                    .addGlue()
                                    .addNode(second));
        pane.setVerticalGroup(pane.createParallelGroup()
                                  .addNode(first)
                                  .addNode(second));

        assertEquals(70.0, pane.minWidth(-1), EPSILON);
        assertEquals(70.0, pane.prefWidth(-1), EPSILON);
        assertEquals(32837.0, pane.maxWidth(-1), EPSILON);
    }

    @Test
    void emptyGroupsComputeAndLayoutWithoutErrors() {
        GroupLayoutPane pane = new GroupLayoutPane();
        pane.setPadding(new Insets(2, 3, 4, 5));
        pane.setHorizontalGroup(pane.createSequentialGroup());
        pane.setVerticalGroup(pane.createParallelGroup());

        assertEquals(8.0, pane.minWidth(-1), EPSILON);
        assertEquals(8.0, pane.prefWidth(-1), EPSILON);
        assertEquals(8.0, pane.maxWidth(-1), EPSILON);
        assertEquals(6.0, pane.minHeight(-1), EPSILON);
        assertEquals(6.0, pane.prefHeight(-1), EPSILON);
        assertEquals(6.0, pane.maxHeight(-1), EPSILON);

        pane.resize(100, 50);
        assertDoesNotThrow(pane::layout);
    }

    @Test
    void zeroSizedLayoutCollapsesManagedNodeSizesToZero() {
        GroupLayoutPane pane = new GroupLayoutPane();
        pane.setPadding(new Insets(5));

        Region node = fixedRegion(20, 30, 40, 20, 30, 40);
        pane.getChildren().add(node);
        pane.setHorizontalGroup(pane.createSequentialGroup().addNode(node));
        pane.setVerticalGroup(pane.createSequentialGroup().addNode(node));

        pane.resize(0, 0);
        pane.layout();

        assertEquals(0.0, node.getWidth(), EPSILON);
        assertEquals(0.0, node.getHeight(), EPSILON);
    }

    @Test
    void zeroPrefSpringsDistributeSpaceWithoutDivisionErrors() {
        GroupLayoutPane pane = new GroupLayoutPane();

        Region first = fixedRegion(0, 0, 100, 10, 10, 10);
        Region second = fixedRegion(0, 0, 100, 10, 10, 10);
        pane.getChildren().addAll(first, second);

        pane.setHorizontalGroup(pane.createSequentialGroup()
                                    .addNode(first)
                                    .addNode(second));
        pane.setVerticalGroup(pane.createParallelGroup()
                                  .addNode(first)
                                  .addNode(second));

        pane.resize(80, 10);
        pane.layout();

        assertEquals(40.0, first.getWidth(), EPSILON);
        assertEquals(40.0, second.getWidth(), EPSILON);
    }

    private static Region fixedRegion(double minWidth, double prefWidth, double maxWidth,
                                      double minHeight, double prefHeight, double maxHeight) {
        Region region = new Region();
        region.setMinSize(minWidth, minHeight);
        region.setPrefSize(prefWidth, prefHeight);
        region.setMaxSize(maxWidth, maxHeight);
        return region;
    }
}
