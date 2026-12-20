/* ====================================================================
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
==================================================================== */

package org.apache.poi.hwmf.draw;

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.util.ThreadLocalUtil;

/**
 * Bounds the rendering of metafiles which are embedded in other metafiles.
 * <p>
 * A metafile can contain other metafiles, e.g. as an EMF+ image or as the image of an EMF+ texture
 * brush, and those are rendered as metafiles of their own. As a metafile can be drawn any number of
 * times by the metafile which contains it, a small file is able to expand into a huge number of
 * renders. Therefore each render of a metafile is to be enclosed by {@link #enter()} and
 * {@link #exit()}, which limits both the nesting depth and the number of metafiles rendered below
 * one outermost metafile. Other embedded images, i.e. bitmaps, aren't counted.
 * <p>
 * The state is kept per thread and not on the graphics context, because the image of a texture brush
 * is rendered into a buffered image with a graphics context of its own. It is released when the
 * outermost metafile is done, so every outermost render starts anew.
 *
 * @since POI 6.1.0
 */
public final class HwmfRenderNesting {
    private static final Logger LOG = PoiLogManager.getLogger(HwmfRenderNesting.class);

    /** Default for the maximum nesting depth of embedded metafiles */
    public static final int DEFAULT_MAX_NESTING_DEPTH = 10;

    /** Default for the maximum number of embedded metafiles rendered below one outermost metafile */
    public static final int DEFAULT_MAX_NESTED_RENDERS = 1000;

    private static int maxNestingDepth = DEFAULT_MAX_NESTING_DEPTH;
    private static int maxNestedRenders = DEFAULT_MAX_NESTED_RENDERS;

    private static final ThreadLocal<State> STATE = new ThreadLocal<>();

    static {
        // allow to clear all thread-locals via ThreadLocalUtil
        ThreadLocalUtil.registerCleaner(STATE::remove);
    }

    private static final class State {
        /** number of metafiles which are currently rendered, the outermost metafile included */
        int active;
        /** number of embedded metafiles rendered so far below the outermost metafile */
        int nestedRenders;
        /** if the skipping of embedded metafiles was already logged for the outermost metafile */
        boolean logged;
    }

    private HwmfRenderNesting() {
    }

    /**
     * @return the maximum nesting depth of embedded metafiles - a metafile which is embedded
     *         in the outermost metafile has a depth of 1
     */
    public static int getMaxNestingDepth() {
        return maxNestingDepth;
    }

    /**
     * @param maxNestingDepth the maximum nesting depth of embedded metafiles - embedded metafiles
     *        which are nested deeper aren't rendered
     */
    public static void setMaxNestingDepth(int maxNestingDepth) {
        HwmfRenderNesting.maxNestingDepth = maxNestingDepth;
    }

    /**
     * @return the maximum number of embedded metafiles rendered below one outermost metafile
     */
    public static int getMaxNestedRenders() {
        return maxNestedRenders;
    }

    /**
     * @param maxNestedRenders the maximum number of embedded metafiles rendered below one outermost
     *        metafile - once it is reached, the remaining embedded metafiles aren't rendered
     */
    public static void setMaxNestedRenders(int maxNestedRenders) {
        HwmfRenderNesting.maxNestedRenders = maxNestedRenders;
    }

    /**
     * Enters the rendering of a metafile.
     *
     * @return {@code true} if the metafile is to be rendered - the caller then needs to call
     *         {@link #exit()} when it is done. {@code false} if the metafile is embedded in another
     *         metafile and one of the limits is exceeded - the metafile is to be skipped and
     *         {@link #exit()} must not be called.
     */
    public static boolean enter() {
        State state = STATE.get();
        if (state == null) {
            // the outermost metafile is always rendered
            state = new State();
            state.active = 1;
            STATE.set(state);
            return true;
        }

        // state.active is the nesting depth of the metafile which is about to be rendered
        if (state.active > maxNestingDepth || state.nestedRenders >= maxNestedRenders) {
            if (!state.logged) {
                state.logged = true;
                LOG.atWarn().log("Skipping embedded metafiles, as the limits were reached - " +
                    "nesting depth: {} (max. {}), embedded metafiles rendered: {} (max. {})",
                    state.active, maxNestingDepth, state.nestedRenders, maxNestedRenders);
            }
            return false;
        }

        state.active++;
        state.nestedRenders++;
        return true;
    }

    /**
     * Leaves the rendering of a metafile, see {@link #enter()}
     */
    public static void exit() {
        final State state = STATE.get();
        if (state != null && --state.active <= 0) {
            STATE.remove();
        }
    }
}
