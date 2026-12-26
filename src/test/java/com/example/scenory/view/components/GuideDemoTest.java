package com.example.scenory.view.components;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class GuideDemoTest {

    @Test
    public void eachStepLightsUpWhenItStarts() {
        assertEquals(0, GuideDemo.stepAt(0));
        for (int i = 0; i < GuideDemo.STEPS.size(); i++) {
            double start = GuideDemo.STEPS.get(i).start();
            assertEquals(i, GuideDemo.stepAt(start));
            assertEquals(i, GuideDemo.stepAt(start + 0.5));
            assertEquals(0, GuideDemo.progressAt(start), 0.001);
        }
    }

    @Test
    public void progressStaysBetweenEmptyAndFull() {
        for (double time = 0; time < 23.6; time += 0.05) {
            double progress = GuideDemo.progressAt(time);
            assertTrue(progress >= 0 && progress <= 1, "at " + time);
        }
    }
}
