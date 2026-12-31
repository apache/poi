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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

final class TestOperatorEnum {

    @Test
    void testText() {
        assertTrue(OperatorEnum.EQUAL.isValid("ABC", "abc", null));
        assertFalse(OperatorEnum.EQUAL.isValid("abd", "abc", null));
        assertFalse(OperatorEnum.NOT_EQUAL.isValid("ABC", "abc", null));
        assertTrue(OperatorEnum.NOT_EQUAL.isValid("abd", "abc", null));
        assertTrue(OperatorEnum.GREATER_THAN.isValid("B", "a", null));
        assertTrue(OperatorEnum.GREATER_THAN.isValid("co-z", "cob", null));
        assertFalse(OperatorEnum.GREATER_THAN.isValid("B", "b", null));
        assertTrue(OperatorEnum.GREATER_OR_EQUAL.isValid("B", "b", null));
        assertTrue(OperatorEnum.LESS_THAN.isValid("a", "B", null));
        assertFalse(OperatorEnum.LESS_THAN.isValid("\u00e9", "e", null));
        assertTrue(OperatorEnum.LESS_OR_EQUAL.isValid("b", "B", null));
        assertTrue(OperatorEnum.BETWEEN.isValid("B", "a", "c"));
        assertFalse(OperatorEnum.NOT_BETWEEN.isValid("B", "a", "c"));
        assertTrue(OperatorEnum.NOT_BETWEEN.isValid("d", "a", "C"));
    }
}
