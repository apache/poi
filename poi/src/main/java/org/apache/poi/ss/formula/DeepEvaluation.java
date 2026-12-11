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

package org.apache.poi.ss.formula;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import org.apache.poi.ss.formula.eval.ValueEval;

/**
 * Keeps the Java stack from overflowing when formula cells refer to each other in a long chain.
 * <p>
 * A formula cell is evaluated recursively by whatever formula reads it. When too many cells are
 * being evaluated at once, the evaluation is abandoned (by throwing an {@link Error} that is caught
 * here), the cell that was needed next is evaluated on its own, and the abandoned evaluation is
 * started again. It now finds the value of that cell in the cache.
 * <p>
 * The cells of an abandoned evaluation still count as being evaluated, so circular references are
 * found just as if there had only been the recursion.
 */
final class DeepEvaluation {
    /** how many cells may be evaluated recursively. Each takes about 15 Java stack frames. */
    static final int MAX_DEPTH = 100;

    /**
     * Not an {@code Exception}, as function implementations may catch those.
     */
    private static final class AbandonedError extends Error {
        private static final long serialVersionUID = 1L;

        AbandonedError() {
            super("Formula evaluation is to be restarted", null, false, false);
        }
    }

    /** What came of evaluating a cell whose value could not be cached: either a value or an exception */
    private record Outcome(ValueEval value, RuntimeException failure) {
    }

    /** The evaluation of a cell, which is started again each time it has to be abandoned */
    private static final class Segment {
        private final FormulaCellCacheEntry _cell;
        private final Supplier<ValueEval> _evaluation;
        /** the cells that were being evaluated when this was last abandoned */
        private final List<FormulaCellCacheEntry> _suspendedCells = new ArrayList<>();
        /** outcomes for the cells this was abandoned for, where not available from the cache */
        private final Map<FormulaCellCacheEntry, Outcome> _outcomes = new HashMap<>();

        Segment(FormulaCellCacheEntry cell, Supplier<ValueEval> evaluation) {
            _cell = cell;
            _evaluation = evaluation;
        }
    }

    /** the evaluation in progress first, followed by the abandoned ones that wait for it */
    private final ArrayDeque<Segment> _segments = new ArrayDeque<>();
    /** the cells being evaluated by the first segment */
    private final List<FormulaCellCacheEntry> _cellsInProgress = new ArrayList<>();
    /** the suspended cells of all the other segments */
    private final Set<FormulaCellCacheEntry> _suspendedCells = new HashSet<>();
    /** set while the evaluation in progress is being abandoned: what to evaluate instead */
    private Segment _next;

    boolean isRunning() {
        return !_segments.isEmpty();
    }

    /**
     * @return whether the evaluation in progress is being abandoned, in which case none of its
     * results can be relied upon
     */
    boolean isAbandoning() {
        return _next != null;
    }

    boolean isTooDeep() {
        return _cellsInProgress.size() >= MAX_DEPTH;
    }

    boolean isSuspended(FormulaCellCacheEntry cell) {
        return _suspendedCells.contains(cell);
    }

    boolean hasSuspendedCells() {
        return !_suspendedCells.isEmpty();
    }

    void startCell(FormulaCellCacheEntry cell) {
        _cellsInProgress.add(cell);
    }

    void endCell() {
        _cellsInProgress.remove(_cellsInProgress.size() - 1);
    }

    /**
     * @return the value of a cell that the evaluation in progress was abandoned for earlier, if
     * the value is not in the cache, otherwise {@code null}
     */
    ValueEval getUncachedValue(FormulaCellCacheEntry cell) {
        Outcome outcome = _segments.element()._outcomes.get(cell);
        if (outcome == null) {
            return null;
        }
        if (outcome.failure() != null) {
            throw outcome.failure();
        }
        return outcome.value();
    }

    /**
     * Abandons the evaluation in progress, to evaluate the specified cell first.
     *
     * @return never returns normally
     */
    Error abandonFor(FormulaCellCacheEntry cell, Supplier<ValueEval> evaluation) {
        // if a user-defined function swallowed the error, then this is not the first attempt
        if (_next == null) {
            Segment segment = _segments.element();
            for (FormulaCellCacheEntry cce : _cellsInProgress) {
                if (_suspendedCells.add(cce)) {
                    segment._suspendedCells.add(cce);
                }
            }
            _next = new Segment(cell, evaluation);
        }
        throw new AbandonedError();
    }

    /**
     * Evaluates a cell, along with any cells that its evaluation has to be abandoned for.
     */
    ValueEval run(FormulaCellCacheEntry cell, Supplier<ValueEval> evaluation) {
        if (isRunning()) {
            throw new IllegalStateException("Already running");
        }
        _segments.push(new Segment(cell, evaluation));
        try {
            while (true) {
                Segment segment = _segments.element();
                ValueEval value = null;
                RuntimeException failure = null;
                try {
                    value = segment._evaluation.get();
                } catch (RuntimeException e) {
                    // irrelevant if abandoned: a user-defined function may have wrapped the error
                    failure = e;
                } catch (AbandonedError e) {
                    if (_next == null) {
                        throw e;
                    }
                }
                if (_next != null) {
                    _segments.push(_next);
                    _next = null;
                    continue;
                }

                _segments.pop();
                Segment waiting = _segments.peek();
                if (waiting == null) {
                    if (failure != null) {
                        throw failure;
                    }
                    return value;
                }
                waiting._suspendedCells.forEach(_suspendedCells::remove);
                waiting._suspendedCells.clear();
                if (failure != null || segment._cell.getValue() == null) {
                    waiting._outcomes.put(segment._cell, new Outcome(value, failure));
                }
            }
        } finally {
            _segments.clear();
            _cellsInProgress.clear();
            _suspendedCells.clear();
            _next = null;
        }
    }
}
