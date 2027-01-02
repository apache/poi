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

package org.apache.poi.hssf.record.aggregates;

import java.util.ArrayList;
import java.util.List;

import org.apache.poi.hssf.model.RecordStream;
import org.apache.poi.hssf.record.DVALRecord;
import org.apache.poi.hssf.record.DVRecord;
import org.apache.poi.ss.formula.FormulaShifter;
import org.apache.poi.ss.formula.ptg.Ptg;
import org.apache.poi.ss.usermodel.helpers.BaseRowColShifter;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellRangeAddressList;

/**
 * Manages the DVALRecord and DVRecords for a single sheet<p>
 * See OOO excelfileformat.pdf section 4.14
 */
public final class DataValidityTable extends RecordAggregate {

    private final DVALRecord _headerRec;
    /**
     * The list of data validations for the current sheet.
     * Note - this may be empty (contrary to OOO documentation)
     */
    private final List<DVRecord> _validationList;

    public DataValidityTable(RecordStream rs) {
        _headerRec = (DVALRecord) rs.getNext();
        List<DVRecord> temp = new ArrayList<>();
        while (rs.peekNextClass() == DVRecord.class) {
            temp.add((DVRecord) rs.getNext());
        }
        _validationList = temp;
    }

    public DataValidityTable() {
        _headerRec = new DVALRecord();
        _validationList = new ArrayList<>();
    }

    @Override
    public void visitContainedRecords(RecordVisitor rv) {
        if (_validationList.isEmpty()) {
            return;
        }
        rv.visitRecord(_headerRec);
        _validationList.forEach(rv::visitRecord);
    }

    public void addDataValidation(DVRecord dvRecord) {
        _validationList.add(dvRecord);
        _headerRec.setDVRecNo(_validationList.size());
    }

    /**
     * Moves the ranges and the formulas of the data validations along with the shifted cells.
     * A data validation is removed when none of its cells is left.
     *
     * @param shifter the formula shifting policy
     * @param externSheetIndex the extern sheet index of the sheet with the data validations
     * @since 6.1.0
     */
    public void updateFormulasAfterCellShift(FormulaShifter shifter, int externSheetIndex) {
        _validationList.removeIf(dv -> !shift(dv, shifter, externSheetIndex));
        _headerRec.setDVRecNo(_validationList.size());
    }

    private static boolean shift(DVRecord dv, FormulaShifter shifter, int externSheetIndex) {
        CellRangeAddressList regions = new CellRangeAddressList();
        for (CellRangeAddress region : dv.getCellRangeAddress().getCellRangeAddresses()) {
            CellRangeAddress shifted = BaseRowColShifter.shiftRange(shifter, region, externSheetIndex);
            if (shifted != null) {
                regions.addCellRangeAddress(shifted);
            }
        }
        if (regions.countRanges() == 0) {
            return false;
        }
        dv.setCellRangeAddress(regions);

        Ptg[] ptgs = dv.getFormula1();
        if (ptgs != null && shifter.adjustFormula(ptgs, externSheetIndex)) {
            dv.setFormula1(ptgs);
        }
        ptgs = dv.getFormula2();
        if (ptgs != null && shifter.adjustFormula(ptgs, externSheetIndex)) {
            dv.setFormula2(ptgs);
        }
        return true;
    }
}
