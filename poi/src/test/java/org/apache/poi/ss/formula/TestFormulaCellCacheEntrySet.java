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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

final class TestFormulaCellCacheEntrySet {

    @Test
    void removeFromEmptySet() {
        FormulaCellCacheEntrySet set = new FormulaCellCacheEntrySet();
        assertFalse(set.remove(new FormulaCellCacheEntry()));
        assertEquals(0, set.toArray().length);
    }

    /** Items used to be added twice after a removal, as it left a gap in front of them */
    @Test
    void behavesLikeAnIdentitySet() {
        for (int seed = 0; seed < 200; seed++) {
            Random random = new Random(seed);
            FormulaCellCacheEntry[] entries = new FormulaCellCacheEntry[30];
            Arrays.setAll(entries, i -> new FormulaCellCacheEntry());

            FormulaCellCacheEntrySet set = new FormulaCellCacheEntrySet();
            Set<FormulaCellCacheEntry> expected = Collections.newSetFromMap(new IdentityHashMap<>());
            for (int step = 0; step < 300; step++) {
                FormulaCellCacheEntry entry = entries[random.nextInt(entries.length)];
                // mostly add, then mostly remove, so that the set grows and shrinks
                boolean add = random.nextInt(4) != 0 ^ (step / 75) % 2 == 1;
                if (add) {
                    assertEquals(expected.add(entry), set.add(entry));
                } else {
                    assertEquals(expected.remove(entry), set.remove(entry));
                }
                FormulaCellCacheEntry[] actual = set.toArray();
                assertEquals(expected.size(), actual.length);
                Set<FormulaCellCacheEntry> actualSet = Collections.newSetFromMap(new IdentityHashMap<>());
                Collections.addAll(actualSet, actual);
                assertEquals(expected, actualSet);
            }
        }
    }
}
