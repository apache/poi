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

package org.apache.poi.xssf.usermodel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.usermodel.BaseTestFormulaEvaluatorHiddenRows;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.AreaReference;
import org.apache.poi.xssf.XSSFITestDataProvider;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTAutoFilter;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTFilterColumn;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTWorksheet;

final class TestXSSFFormulaEvaluatorHiddenRows extends BaseTestFormulaEvaluatorHiddenRows {

    TestXSSFFormulaEvaluatorHiddenRows() {
        super(XSSFITestDataProvider.instance);
    }

    @Override
    protected void applyFilter(Sheet sheet) {
        CTWorksheet worksheet = ((XSSFSheet) sheet).getCTWorksheet();
        addCriteria(worksheet.isSetAutoFilter() ? worksheet.getAutoFilter() : worksheet.addNewAutoFilter());
    }

    private static void addCriteria(CTAutoFilter filter) {
        filter.setRef("A1:B4");
        CTFilterColumn column = filter.addNewFilterColumn();
        column.setColId(0);
        column.addNewFilters().addNewFilter().setVal("10");
    }

    @Test
    void filteredTable() {
        XSSFTable table = ((XSSFSheet) data).createTable(new AreaReference("A1:B4", SpreadsheetVersion.EXCEL2007));
        hideRow(data, 2, true);
        formula("E6", "SUBTOTAL(9,A2:A4)");
        afterVisibilityChange();
        assertEquals(60, num("E6"), DELTA);

        // a button that is hidden is not a filter
        CTAutoFilter filter = table.getCTTable().isSetAutoFilter()
                ? table.getCTTable().getAutoFilter() : table.getCTTable().addNewAutoFilter();
        CTFilterColumn column = filter.addNewFilterColumn();
        column.setColId(1);
        column.setHiddenButton(true);
        afterVisibilityChange();
        assertEquals(60, num("E6"), DELTA);

        addCriteria(filter);
        afterVisibilityChange();
        assertEquals(40, num("E6"), DELTA);
    }

    @Test
    void filterMode() {
        hideRow(data, 2, true);
        formula("E6", "SUBTOTAL(9,A2:A4)");
        ((XSSFSheet) data).getCTWorksheet().addNewSheetPr().setFilterMode(true);
        afterVisibilityChange();
        assertEquals(40, num("E6"), DELTA);
    }
}
