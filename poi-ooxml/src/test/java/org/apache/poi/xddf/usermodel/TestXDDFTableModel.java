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

package org.apache.poi.xddf.usermodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.apache.xmlbeans.XmlObject;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTable;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableCell;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableCellProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTablePartStyle;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableStyle;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableStyleCellStyle;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextBody;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextAnchoringType;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextVerticalType;

class TestXDDFTableModel {

    @Test
    void testTableProperties() {
        XDDFTable table = XDDFTable.newInstance();
        assertNull(table.getProperties());
        assertNull(table.getGrid());

        XDDFTableProperties props = table.getOrCreateProperties();
        assertSame(props.getXmlObject(), table.getProperties().getXmlObject());

        assertNull(props.getTableStyleId());
        assertNull(props.getFirstRow());
        assertNull(props.getBandCol());
        assertNull(props.getRtl());

        props.setTableStyleId("{5C22544A-7EE6-4342-B048-85BDC9FD1C3A}");
        assertEquals("{5C22544A-7EE6-4342-B048-85BDC9FD1C3A}", props.getTableStyleId());
        props.setTableStyleId(null);
        assertNull(props.getTableStyleId());

        props.setFirstRow(true);
        props.setBandCol(false);
        props.setRtl(true);
        assertEquals(Boolean.TRUE, props.getFirstRow());
        assertEquals(Boolean.FALSE, props.getBandCol());
        assertEquals(Boolean.TRUE, props.getRtl());

        props.setFirstRow(null);
        props.setBandCol(null);
        props.setRtl(null);
        assertNull(props.getFirstRow());
        assertNull(props.getBandCol());
        assertNull(props.getRtl());
    }

    @Test
    void testTableGrid() {
        XDDFTable table = XDDFTable.newInstance();
        XDDFTableGrid grid = table.getOrCreateGrid();
        assertSame(grid.getXmlObject(), table.getGrid().getXmlObject());
        assertEquals(0, grid.getColumnCount());

        grid.addColumn(1000);
        grid.addColumn(2000);
        assertEquals(2, grid.getColumnCount());
        assertEquals(1000, grid.getColumnWidth(0));
        assertEquals(2000, grid.getColumnWidth(1));

        grid.setColumnWidth(0, 500);
        assertEquals(500, grid.getColumnWidth(0));

        grid.insertColumn(1, 750);
        assertEquals(3, grid.getColumnCount());
        assertEquals(750, grid.getColumnWidth(1));
        assertEquals(2000, grid.getColumnWidth(2));

        grid.removeColumn(0);
        assertEquals(2, grid.getColumnCount());
        assertEquals(750, grid.getColumnWidth(0));
    }

    @Test
    void testTableRowsAndCells() {
        XDDFTable table = XDDFTable.newInstance();
        table.getOrCreateGrid();
        assertEquals(0, table.getRowCount());
        assertTrue(table.getRows().isEmpty());

        XDDFTableRow row = table.addRow();
        assertEquals(1, table.getRowCount());
        assertSame(row.getXmlObject(), table.getRow(0).getXmlObject());

        row.setHeight(254000);
        assertEquals(254000, row.getHeight());

        XDDFTableRow inserted = table.insertRow(0);
        inserted.setHeight(127000);
        assertEquals(2, table.getRowCount());
        assertEquals(127000, table.getRow(0).getHeight());
        assertEquals(254000, table.getRow(1).getHeight());

        table.removeRow(0);
        assertEquals(1, table.getRowCount());
        assertEquals(254000, table.getRow(0).getHeight());

        assertEquals(0, row.getCellCount());
        XDDFTableCell cell = row.addCell();
        assertEquals(1, row.getCellCount());
        assertSame(cell.getXmlObject(), row.getCell(0).getXmlObject());

        XDDFTableCell insertedCell = row.insertCell(0);
        assertEquals(2, row.getCellCount());
        assertSame(insertedCell.getXmlObject(), row.getCell(0).getXmlObject());

        row.removeCell(0);
        assertEquals(1, row.getCellCount());
        assertSame(cell.getXmlObject(), row.getCell(0).getXmlObject());
        assertEquals(1, row.getCells().size());
    }

    @Test
    void testTableCell() {
        XDDFTableCell cell = XDDFTableCell.newInstance();
        assertNull(cell.getProperties());
        assertNull(cell.getTextBody());
        assertNull(cell.getId());

        assertEquals(1, cell.getRowSpan());
        assertEquals(1, cell.getGridSpan());
        assertFalse(cell.isHMerge());
        assertFalse(cell.isVMerge());

        cell.setRowSpan(2);
        cell.setGridSpan(3);
        cell.setHMerge(true);
        cell.setVMerge(true);
        cell.setId("cell-1");

        assertEquals(2, cell.getRowSpan());
        assertEquals(3, cell.getGridSpan());
        assertTrue(cell.isHMerge());
        assertTrue(cell.isVMerge());
        assertEquals("cell-1", cell.getId());

        cell.setHMerge(false);
        cell.setVMerge(false);
        assertFalse(cell.isHMerge());
        assertFalse(cell.isVMerge());

        cell.unsetRowSpan();
        cell.unsetGridSpan();
        assertEquals(1, cell.getRowSpan());
        assertEquals(1, cell.getGridSpan());

        XDDFTableCellProperties props = cell.getOrCreateProperties();
        assertSame(props.getXmlObject(), cell.getProperties().getXmlObject());

        CTTextBody body = CTTextBody.Factory.newInstance();
        cell.setTextBody(body);
        assertNotNull(cell.getTextBody());
    }

    @Test
    void testTableCellProperties() {
        XDDFTableCell cell = XDDFTableCell.newInstance();
        XDDFTableCellProperties props = cell.getOrCreateProperties();

        assertNull(props.getLeftMargin());
        assertNull(props.getAnchor());
        assertNull(props.getTextDirection());
        assertNull(props.getFillProperties());
        assertNull(props.getLeftLineProperties());

        props.setLeftMargin(12700);
        props.setRightMargin(25400);
        props.setTopMargin(38100);
        props.setBottomMargin(50800);
        assertEquals(12700L, props.getLeftMargin().longValue());
        assertEquals(25400L, props.getRightMargin().longValue());
        assertEquals(38100L, props.getTopMargin().longValue());
        assertEquals(50800L, props.getBottomMargin().longValue());

        props.unsetLeftMargin();
        assertNull(props.getLeftMargin());

        props.setAnchor(STTextAnchoringType.CTR);
        assertEquals(STTextAnchoringType.CTR, props.getAnchor());
        props.setAnchor(null);
        assertNull(props.getAnchor());

        props.setTextDirection(STTextVerticalType.VERT);
        assertEquals(STTextVerticalType.VERT, props.getTextDirection());
        props.setTextDirection(null);
        assertNull(props.getTextDirection());

        props.setFillProperties(new XDDFSolidFillProperties(XDDFColor.from(PresetColor.RED)));
        assertInstanceOf(XDDFSolidFillProperties.class, props.getFillProperties());
        props.setFillProperties(null);
        assertNull(props.getFillProperties());

        XDDFLineProperties left = props.getOrCreateLeftLineProperties();
        left.setWidth(1.5);
        assertEquals(1.5, props.getLeftLineProperties().getWidth().doubleValue());
        assertNotNull(props.getOrCreateTopLineProperties());
        assertNotNull(props.getOrCreateRightLineProperties());
        assertNotNull(props.getOrCreateBottomLineProperties());

        props.unsetLeftLineProperties();
        assertNull(props.getLeftLineProperties());
    }

    @Test
    void testTableStyle() {
        CTTableStyle ctStyle = CTTableStyle.Factory.newInstance();
        XDDFTableStyle style = new XDDFTableStyle(ctStyle);

        assertNull(style.getStyleId());
        assertNull(style.getStyleName());
        assertNull(style.getPartStyle(XDDFTableStyle.TablePart.wholeTbl));

        style.setStyleId("{5C22544A-7EE6-4342-B048-85BDC9FD1C3A}");
        style.setStyleName("my style");
        assertEquals("{5C22544A-7EE6-4342-B048-85BDC9FD1C3A}", style.getStyleId());
        assertEquals("my style", style.getStyleName());

        ctStyle.addNewWholeTbl();
        ctStyle.addNewBand1H();
        assertSame(ctStyle.getWholeTbl(), style.getPartStyle(XDDFTableStyle.TablePart.wholeTbl).getXmlObject());
        assertSame(ctStyle.getBand1H(), style.getPartStyle(XDDFTableStyle.TablePart.band1H).getXmlObject());
        assertNull(style.getPartStyle(XDDFTableStyle.TablePart.firstRow));
    }

    @Test
    void testTablePartStyle() {
        XDDFTablePartStyle part = new XDDFTablePartStyle(CTTablePartStyle.Factory.newInstance());

        assertNull(part.getTextStyle());
        assertNull(part.getCellStyle());

        XDDFTableStyleTextStyle textStyle = part.getOrCreateTextStyle();
        textStyle.setBold(OnOffStyleType.ON);
        assertEquals(OnOffStyleType.ON, part.getTextStyle().getBold());

        XDDFTableStyleCellStyle cellStyle = part.getOrCreateCellStyle();
        assertEquals(cellStyle.getXmlObject(), part.getCellStyle().getXmlObject());
    }

    @Test
    void testTableStyleCellStyle() {
        XDDFTableStyleCellStyle style = new XDDFTableStyleCellStyle(CTTableStyleCellStyle.Factory.newInstance());

        assertFalse(style.isSetFill());
        assertFalse(style.isSetFillReference());
        assertNull(style.getFillProperties());
        assertNull(style.getFillReference());

        style.setFillProperties(new XDDFSolidFillProperties(XDDFColor.from(PresetColor.BLUE)));
        assertTrue(style.isSetFill());
        assertInstanceOf(XDDFSolidFillProperties.class, style.getFillProperties());
        style.setFillProperties(null);
        assertFalse(style.isSetFill());

        XDDFStyleMatrixReference reference = style.getOrCreateFillReference();
        reference.setIndex(3);
        reference.setColor(XDDFColor.from(PresetColor.GREEN));
        assertEquals(3, style.getFillReference().getIndex());
        assertNotNull(style.getFillReference().getColor());

        style.setFillReference(null);
        assertFalse(style.isSetFillReference());
        assertNull(style.getFillReference());
    }

    @Test
    void testTableCellWrapping() {
        CTTableCell bean = CTTableCell.Factory.newInstance();
        XDDFTableCell cell = XDDFTableCell.of(bean);
        assertSame(bean, cell.getXmlObject());
        assertSame(bean, XDDFTableCell.of((XmlObject) bean).getXmlObject());
        assertNull(XDDFTableCell.of(CTTable.Factory.newInstance()));
        assertNull(XDDFTableCell.of((CTTableCell) null));

        XDDFTableCellProperties props = new XDDFTableCellProperties(CTTableCellProperties.Factory.newInstance());
        assertEquals(props.getXmlObject(), XDDFTableCellProperties.of(props.getXmlObject()).getXmlObject());
        assertNull(XDDFTableCellProperties.of(null));
    }
}
