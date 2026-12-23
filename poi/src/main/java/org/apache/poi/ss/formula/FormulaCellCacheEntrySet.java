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

/**
 * A custom implementation of {@link java.util.HashSet} in order to reduce memory consumption.
 *
 * Profiling tests (Oct 2008) have shown that each element {@link FormulaCellCacheEntry} takes
 * around 32 bytes to store in a HashSet, but around 6 bytes to store here.  For Spreadsheets with
 * thousands of formula cells with multiple interdependencies, the savings can be very significant.
 */
final class FormulaCellCacheEntrySet {
    /* package */ static final FormulaCellCacheEntry[] EMPTY_ARRAY = { };

    private int _size;
    private FormulaCellCacheEntry[] _arr;

    public FormulaCellCacheEntrySet() {
        _arr = EMPTY_ARRAY;
    }

    public FormulaCellCacheEntry[] toArray() {
        int nItems = _size;
        if (nItems < 1) {
            return EMPTY_ARRAY;
        }
        FormulaCellCacheEntry[] result = new FormulaCellCacheEntry[nItems];
        int j=0;
        for (FormulaCellCacheEntry cce : _arr) {
            if (cce != null) {
                result[j++] = cce;
            }
        }
        if (j!= nItems) {
            throw new IllegalStateException("size mismatch");
        }
        return result;
    }


    /**
     * @return {@code false} if the entry was already present
     */
    public boolean add(CellCacheEntry cce) {
        if (_size * 3 >= _arr.length * 2) {
            // re-hash
            FormulaCellCacheEntry[] prevArr = _arr;
            FormulaCellCacheEntry[] newArr = new FormulaCellCacheEntry[4 + _arr.length * 3 / 2]; // grow 50%
            for(int i=0; i<prevArr.length; i++) {
                FormulaCellCacheEntry prevCce = _arr[i];
                if (prevCce != null) {
                    addInternal(newArr, prevCce);
                }
            }
            _arr = newArr;
        }
        if (addInternal(_arr, cce)) {
            _size++;
            return true;
        }
        return false;
    }


    private static boolean addInternal(CellCacheEntry[] arr, CellCacheEntry cce) {
        int startIx = getStartIndex(cce, arr.length);

        for(int i=startIx; i<arr.length; i++) {
            CellCacheEntry item = arr[i];
            if (item == cce) {
                // already present
                return false;
            }
            if (item == null) {
                arr[i] = cce;
                return true;
            }
        }
        for(int i=0; i<startIx; i++) {
            CellCacheEntry item = arr[i];
            if (item == cce) {
                // already present
                return false;
            }
            if (item == null) {
                arr[i] = cce;
                return true;
            }
        }
        throw new IllegalStateException("No empty space found");
    }

    public boolean remove(CellCacheEntry cce) {
        FormulaCellCacheEntry[] arr = _arr;

        if (_size * 3 < _arr.length && _arr.length > 8) {
            // re-hash
            boolean found = false;
            FormulaCellCacheEntry[] prevArr = _arr;
            FormulaCellCacheEntry[] newArr = new FormulaCellCacheEntry[_arr.length / 2]; // shrink 50%
            for(int i=0; i<prevArr.length; i++) {
                FormulaCellCacheEntry prevCce = _arr[i];
                if (prevCce != null) {
                    if (prevCce == cce) {
                        found=true;
                        _size--;
                        // skip it
                        continue;
                    }
                    addInternal(newArr, prevCce);
                }
            }
            _arr = newArr;
            return found;
        }
        // else - usual case
        // delete single element (without re-hashing)

        if (_size == 0) {
            return false;
        }

        // there are no gaps between the start index of an item and the item, so an empty slot ends the search
        int ix = getStartIndex(cce, arr.length);
        while (arr[ix] != cce) {
            if (arr[ix] == null) {
                return false;
            }
            ix = (ix + 1) % arr.length;
        }
        closeGap(arr, ix);
        _size--;
        return true;
    }

    /**
     * Empties a slot, and moves later items back where needed, so that no item is
     * separated from its start index by an empty slot. {@link #add(CellCacheEntry)}
     * relies on that to find out that an item is already present.
     */
    private static void closeGap(CellCacheEntry[] arr, int removedIx) {
        int len = arr.length;
        int gap = removedIx;
        for (int i = (gap + 1) % len; arr[i] != null; i = (i + 1) % len) {
            int distanceToStart = (i - getStartIndex(arr[i], len) + len) % len;
            int distanceToGap = (i - gap + len) % len;
            if (distanceToStart >= distanceToGap) {
                arr[gap] = arr[i];
                gap = i;
            }
        }
        arr[gap] = null;
    }

    private static int getStartIndex(CellCacheEntry cce, int length) {
        return Math.abs(cce.hashCode() % length);
    }
}
