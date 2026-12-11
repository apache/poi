/*
 *  ====================================================================
 *    Licensed to the Apache Software Foundation (ASF) under one or more
 *    contributor license agreements.  See the NOTICE file distributed with
 *    this work for additional information regarding copyright ownership.
 *    The ASF licenses this file to You under the Apache License, Version 2.0
 *    (the "License"); you may not use this file except in compliance with
 *    the License.  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 * ====================================================================
 */
package org.apache.poi.hwpf.sprm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.apache.poi.hwpf.usermodel.TableProperties;
import org.apache.poi.util.LittleEndian;
import org.junit.jupiter.api.Test;

public class TableSprmUncompressorTest {
    @Test
    void testSprmTDefTable() {
        final byte[] example = { (byte) 0x08, (byte) 0xD6, (byte) 0x2F,
                (byte) 0x00, (byte) 0x02, (byte) 0x94, (byte) 0xFF,
                (byte) 0x53, (byte) 0x03, (byte) 0x60, (byte) 0x13,
                (byte) 0x00, (byte) 0x06, (byte) 0xBF, (byte) 0x03,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x06, (byte) 0x0D, (byte) 0x10,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00 };

        SprmOperation sprmOperation = new SprmOperation( example, 0 );
        assertEquals( SprmOperation.TYPE_TAP, sprmOperation.getType() );
        assertEquals( (short) 0x08, sprmOperation.getOperation() );

        TableProperties tableProperties = new TableProperties();
        TableSprmUncompressor.unCompressTAPOperation( tableProperties,
                sprmOperation );

        assertEquals( 2, tableProperties.getItcMac() );
        assertEquals( 3, tableProperties.getRgdxaCenter().length );
        assertEquals( (short) 0xff94, tableProperties.getRgdxaCenter()[0] );
        assertEquals( (short) 0x0353, tableProperties.getRgdxaCenter()[1] );
        assertEquals( (short) 0x1360, tableProperties.getRgdxaCenter()[2] );

        assertEquals( 2, tableProperties.getRgtc().length );
        assertEquals( (short) 0x03bf, tableProperties.getRgtc()[0].getWWidth() );
        assertEquals( (short) 0x100d, tableProperties.getRgtc()[1].getWWidth() );
    }

    @Test
    void testSprmTDefTableHighItcMac() {
        // the same sprmTDefTable as above, but with itcMac (the cell count, one byte at
        // index 4) set to 0x80. Read as a signed byte that is -128, so the cell arrays
        // were allocated with a negative length and uncompressTAP threw a raw
        // NegativeArraySizeException out of HWPF table parsing on a crafted .doc.
        final byte[] sprm = { (byte) 0x08, (byte) 0xD6, (byte) 0x2F,
                (byte) 0x00, (byte) 0x80, (byte) 0x94, (byte) 0xFF,
                (byte) 0x53, (byte) 0x03, (byte) 0x60, (byte) 0x13,
                (byte) 0x00, (byte) 0x06, (byte) 0xBF, (byte) 0x03,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x06, (byte) 0x0D, (byte) 0x10,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00,
                (byte) 0x00, (byte) 0x00, (byte) 0x00, (byte) 0x00 };

        // the sprms of a PAPX start after a 2-byte istd
        final byte[] buf = new byte[2 + sprm.length];
        System.arraycopy( sprm, 0, buf, 2, sprm.length );
        SprmBuffer sprmBuffer = new SprmBuffer( buf, 2 );

        TableProperties tableProperties = TableSprmUncompressor.uncompressTAP( sprmBuffer );

        // 128 cells is both more than a row can hold and more than the 47-byte operand
        // holds, so the leading count is not used and the sprm is skipped rather than
        // half applied: the properties stay consistent and every descriptor is present
        assertEquals( 1, tableProperties.getItcMac() );
        assertEquals( 1, tableProperties.getRgdxaCenter().length );
        assertEquals( 1, tableProperties.getRgtc().length );
        assertNotNull( tableProperties.getRgtc()[0] );
    }

    @Test
    void testSprmTDefTableWellFormedHighItcMac() {
        // a sprmTDefTable whose operand does hold all 128 cells it claims, so only the
        // cell count itself is out of range. A row holds at most 63 cells, so the sprm
        // is skipped and the properties keep the cells they were built with.
        final int itcMac = 128;
        final int operandSize = 1 + ( itcMac + 1 ) * 2 + itcMac * 20;
        final byte[] example = new byte[4 + operandSize];
        LittleEndian.putShort( example, 0, (short) 0xD608 );
        LittleEndian.putUShort( example, 2, operandSize );
        example[4] = (byte) itcMac;
        for ( int x = 0; x <= itcMac; x++ ) {
            LittleEndian.putShort( example, 5 + x * 2, (short) ( 100 * x ) );
        }

        SprmOperation sprmOperation = new SprmOperation( example, 0 );
        assertEquals( SprmOperation.TYPE_TAP, sprmOperation.getType() );
        assertEquals( (short) 0x08, sprmOperation.getOperation() );

        TableProperties tableProperties = new TableProperties( (short) 2 );
        TableSprmUncompressor.unCompressTAPOperation( tableProperties, sprmOperation );

        assertEquals( 2, tableProperties.getItcMac() );
        assertEquals( 2, tableProperties.getRgtc().length );
        assertNotNull( tableProperties.getRgtc()[0] );
        assertNotNull( tableProperties.getRgtc()[1] );
    }

    @Test
    void testSprmTDefTableTruncatedOperand() {
        // a sprmTDefTable that declares two cells but whose operand stops before the
        // three cell boundaries. The arrays used to be sized from the count and set on
        // the properties before the boundaries were read, so the swallowed
        // ArrayIndexOutOfBoundsException left a cell count with no data behind it.
        final byte[] example = { (byte) 0x08, (byte) 0xD6, (byte) 0x04, (byte) 0x00,
                (byte) 0x02, (byte) 0x94, (byte) 0xFF, (byte) 0x53 };

        SprmOperation sprmOperation = new SprmOperation( example, 0 );
        assertEquals( SprmOperation.TYPE_TAP, sprmOperation.getType() );
        assertEquals( (short) 0x08, sprmOperation.getOperation() );

        TableProperties tableProperties = new TableProperties( (short) 1 );
        TableSprmUncompressor.unCompressTAPOperation( tableProperties, sprmOperation );

        assertEquals( 1, tableProperties.getItcMac() );
        assertEquals( 1, tableProperties.getRgdxaCenter().length );
        assertEquals( 1, tableProperties.getRgtc().length );
        assertNotNull( tableProperties.getRgtc()[0] );
    }

    @Test
    void testSprmTDefTableCellCountLimit() {
        // 63 cells is the most a row can hold: applied in full
        TableProperties tableProperties = new TableProperties( (short) 1 );
        TableSprmUncompressor.unCompressTAPOperation( tableProperties, defTable( 63 ) );

        assertEquals( 63, tableProperties.getItcMac() );
        assertEquals( 64, tableProperties.getRgdxaCenter().length );
        assertEquals( 63, tableProperties.getRgtc().length );
        for ( int x = 0; x <= 63; x++ ) {
            assertEquals( (short) ( 100 * x ), tableProperties.getRgdxaCenter()[x] );
        }
        for ( int x = 0; x < 63; x++ ) {
            assertEquals( (short) ( x + 1 ), tableProperties.getRgtc()[x].getWWidth() );
        }

        // 64 cells is one too many, even though the operand holds them all: skipped
        tableProperties = new TableProperties( (short) 1 );
        TableSprmUncompressor.unCompressTAPOperation( tableProperties, defTable( 64 ) );

        assertEquals( 1, tableProperties.getItcMac() );
        assertEquals( 1, tableProperties.getRgdxaCenter().length );
        assertEquals( 1, tableProperties.getRgtc().length );
        assertNotNull( tableProperties.getRgtc()[0] );
    }

    /**
     * @return a sprmTDefTable whose operand holds all the cells it declares: boundary x is
     *         100 * x and the width of cell x is x + 1
     */
    private static SprmOperation defTable( int itcMac ) {
        final int operandSize = 1 + ( itcMac + 1 ) * 2 + itcMac * 20;
        final byte[] sprm = new byte[4 + operandSize];
        LittleEndian.putShort( sprm, 0, (short) 0xD608 );
        // cb is the size of what follows it, plus one
        LittleEndian.putUShort( sprm, 2, operandSize + 1 );
        sprm[4] = (byte) itcMac;
        for ( int x = 0; x <= itcMac; x++ ) {
            LittleEndian.putShort( sprm, 5 + x * 2, (short) ( 100 * x ) );
        }
        final int startOfTCs = 5 + ( itcMac + 1 ) * 2;
        for ( int x = 0; x < itcMac; x++ ) {
            // wWidth follows the two bytes of flags
            LittleEndian.putShort( sprm, startOfTCs + x * 20 + 2, (short) ( x + 1 ) );
        }

        SprmOperation sprmOperation = new SprmOperation( sprm, 0 );
        assertEquals( SprmOperation.TYPE_TAP, sprmOperation.getType() );
        assertEquals( (short) 0x08, sprmOperation.getOperation() );
        return sprmOperation;
    }
}
