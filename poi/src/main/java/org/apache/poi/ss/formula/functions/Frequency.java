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

package org.apache.poi.ss.formula.functions;

import org.apache.poi.ss.formula.CacheAreaEval;
import org.apache.poi.ss.formula.eval.EvaluationException;
import org.apache.poi.ss.formula.eval.NumberEval;
import org.apache.poi.ss.formula.eval.ValueEval;

import java.util.Arrays;

/**
 * Implementation of Excel 'Analysis ToolPak' function FREQUENCY()<br>
 * Returns a frequency distribution as a vertical array
 * <p>
 * <b>Syntax</b><br>
 * <b>FREQUENCY</b>(<b>data_array</b>, <b>bins_array</b>)
 * <p>
 * <b>data_array</b> Required. An array of or reference to a set of values for which you want to count frequencies.
 * If data_array contains no values, FREQUENCY returns an array of zeros.<br>
 * <b>bins_array</b> Required. An array of or reference to intervals into which you want to group the values in data_array.
 * If bins_array contains no values, FREQUENCY returns the number of elements in data_array.<br>
 */
public class Frequency extends Fixed2ArgFunction {
    public static final Function instance = new Frequency();

    private Frequency() {
        // enforce singleton
    }

    @Override
    public ValueEval evaluate(int srcRowIndex, int srcColumnIndex, ValueEval arg0, ValueEval arg1) {
        MatrixFunction.MutableValueCollector collector = new MatrixFunction.MutableValueCollector(false, false);

        double[] values;
        double[] bins;
        try {
            values = collector.collectValues(arg0);
            bins = collector.collectValues(arg1);
        } catch (EvaluationException e) {
            return e.getErrorEval();
        }

        int[] histogram = histogram(values, bins);
        NumberEval[] result = Arrays.stream(histogram).boxed().map(NumberEval::new).toArray(NumberEval[]::new);
        return new CacheAreaEval(srcRowIndex, srcColumnIndex,
                srcRowIndex + result.length - 1, srcColumnIndex, result);
    }

    /**
     * Counts the values that fall into each bin. As in Excel, the bins do not need to be sorted:
     * the count for a bin is the number of values that are greater than the next-lower bin
     * and less than or equal to this bin, and the counts are returned in the original order of
     * {@code bins}. If a bin value occurs more than once, only its first occurrence gets the count
     * and the others get 0. The extra last element counts the values greater than every bin.
     */
    static int[] histogram(double[] values, double[] bins) {
        // positions of the bins in ascending order of their values (stable, so equal bins keep their order)
        Integer[] order = new Integer[bins.length];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        Arrays.sort(order, (a, b) -> Double.compare(bins[a], bins[b]));
        double[] sortedBins = new double[bins.length];
        for (int i = 0; i < order.length; i++) {
            sortedBins[i] = bins[order[i]];
        }

        int[] histogram = new int[bins.length + 1];
        for (double val : values) {
            int idx = findBin(val, sortedBins);
            histogram[idx < sortedBins.length ? order[idx] : bins.length]++;
        }
        return histogram;
    }

    /**
     * @return the index of the first element of {@code sortedBins} that is greater than or equal to
     * {@code value}, or {@code sortedBins.length} if {@code value} is greater than every element
     */
    private static int findBin(double value, double[] sortedBins) {
        int low = 0;
        int high = sortedBins.length;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (sortedBins[mid] < value) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }
}
