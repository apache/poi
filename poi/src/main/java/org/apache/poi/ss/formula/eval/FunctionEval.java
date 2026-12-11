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

package org.apache.poi.ss.formula.eval;

import java.util.Collection;
import java.util.Collections;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReferenceArray;

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ss.formula.atp.AnalysisToolPak;
import org.apache.poi.ss.formula.function.FunctionMetadata;
import org.apache.poi.ss.formula.function.FunctionMetadataRegistry;
import org.apache.poi.ss.formula.functions.*;

/**
 * Mappings from the Excel functions to our evaluation implementations
 *  (where available)
 */
public final class FunctionEval {
    private FunctionEval() {
        // no instances of this class
    }

    private static final Logger LOG = PoiLogManager.getLogger(FunctionEval.class);

    /**
     * Some function IDs that require special treatment
     */
    private static final class FunctionID {
        /** 1 */
        public static final int IF = FunctionMetadataRegistry.FUNCTION_INDEX_IF;
        /** 4 */
        public static final int SUM = FunctionMetadataRegistry.FUNCTION_INDEX_SUM;
        /** 78 */
        public static final int OFFSET = 78;
        /** 100 */
        public static final int CHOOSE = FunctionMetadataRegistry.FUNCTION_INDEX_CHOOSE;
        /** 148 */
        public static final int INDIRECT = FunctionMetadataRegistry.FUNCTION_INDEX_INDIRECT;
        /** 255 */
        public static final int EXTERNAL_FUNC = FunctionMetadataRegistry.FUNCTION_INDEX_EXTERNAL;
    }

    /**
     * Array elements corresponding to unimplemented functions are <code>null</code>
     */
    private static final AtomicReferenceArray<Function> functions = new AtomicReferenceArray<>(produceFunctions());

    /**
     * See <a href="https://www.openoffice.org/sc/excelfileformat.pdf">Apache Open Office Excel File Format,
     * Section 3.11 Built-In Sheet Functions</a>
     */
    private static Function[] produceFunctions() {
        Function[] retval = new Function[368];

        retval[0] = new Count();
        retval[FunctionID.IF] = new IfFunc(); //nominally 1
        retval[2] = LogicalFunction.ISNA;
        retval[3] = LogicalFunction.ISERROR;
        retval[FunctionID.SUM] = AggregateFunction.SUM; //nominally 4
        retval[5] = AggregateFunction.AVERAGE;
        retval[6] = AggregateFunction.MIN;
        retval[7] = AggregateFunction.MAX;
        retval[8] = RowFunc::evaluate; // ROW
        retval[9] = Column::evaluate;
        retval[10] = Na::evaluate;
        retval[11] = new Npv();
        retval[12] = AggregateFunction.STDEV;
        retval[13] = NumericFunction.DOLLAR;
        retval[14] = new Fixed();
        retval[15] = NumericFunction.SIN;
        retval[16] = NumericFunction.COS;
        retval[17] = NumericFunction.TAN;
        retval[18] = NumericFunction.ATAN;
        retval[19] = NumericFunction.PI;
        retval[20] = NumericFunction.SQRT;
        retval[21] = NumericFunction.EXP;
        retval[22] = NumericFunction.LN;
        retval[23] = NumericFunction.LOG10;
        retval[24] = NumericFunction.ABS;
        retval[25] = NumericFunction.INT;
        retval[26] = NumericFunction.SIGN;
        retval[27] = NumericFunction.ROUND;
        retval[28] = new Lookup();
        retval[29] = new Index();
        retval[30] = new Rept();
        retval[31] = TextFunction.MID;
        retval[32] = TextFunction.LEN;
        retval[33] = new Value();
        retval[34] = BooleanFunction.TRUE;
        retval[35] = BooleanFunction.FALSE;
        retval[36] = BooleanFunction.AND;
        retval[37] = BooleanFunction.OR;
        retval[38] = BooleanFunction.NOT;
        retval[39] = NumericFunction.MOD;
        retval[40] = new DStarRunner(DStarRunner.DStarAlgorithmEnum.DCOUNT);
        retval[41] = new DStarRunner(DStarRunner.DStarAlgorithmEnum.DSUM);
        retval[42] = new DStarRunner(DStarRunner.DStarAlgorithmEnum.DAVERAGE);
        retval[43] = new DStarRunner(DStarRunner.DStarAlgorithmEnum.DMIN);
        retval[44] = new DStarRunner(DStarRunner.DStarAlgorithmEnum.DMAX);
        retval[45] = new DStarRunner(DStarRunner.DStarAlgorithmEnum.DSTDEV);
        retval[46] = AggregateFunction.VAR;
        retval[47] = new DStarRunner(DStarRunner.DStarAlgorithmEnum.DVAR);
        retval[48] = TextFunction.TEXT;
        retval[49] = LinEst.LINEST;
        retval[50] = new Trend();
        retval[51] = LinEst.LOGEST;
        retval[52] = Trend.GROWTH;

        retval[56] = FinanceFunction.PV;
        retval[57] = FinanceFunction.FV;
        retval[58] = FinanceFunction.NPER;
        retval[59] = FinanceFunction.PMT;
        retval[60] = new Rate();
        retval[61] = new Mirr();
        retval[62] = new Irr();
        retval[63] = NumericFunction.RAND;
        retval[64] = new Match();
        retval[65] = DateFunc.instance;
        retval[66] = new TimeFunc();
        retval[67] = CalendarFieldFunction.DAY;
        retval[68] = CalendarFieldFunction.MONTH;
        retval[69] = CalendarFieldFunction.YEAR;
        retval[70] = WeekdayFunc.instance;
        retval[71] = CalendarFieldFunction.HOUR;
        retval[72] = CalendarFieldFunction.MINUTE;
        retval[73] = CalendarFieldFunction.SECOND;
        retval[74] = Now::evaluate;
        retval[75] = new Areas();
        retval[76] = new Rows();
        retval[77] = new Columns();
        retval[FunctionID.OFFSET] = new Offset(); //nominally 78

        retval[82] = TextFunction.SEARCH;
        retval[83] = MatrixFunction.TRANSPOSE;

        retval[86] = new Type();

        retval[97] = NumericFunction.ATAN2;
        retval[98] = NumericFunction.ASIN;
        retval[99] = NumericFunction.ACOS;
        retval[FunctionID.CHOOSE] = new Choose(); //nominally 100
        retval[101] = new Hlookup();
        retval[102] = new Vlookup();

        retval[105] = LogicalFunction.ISREF;

        retval[109] = NumericFunction.LOG;

        retval[111] = TextFunction.CHAR;
        retval[112] = TextFunction.LOWER;
        retval[113] = TextFunction.UPPER;
        retval[114] = TextFunction.PROPER;
        retval[115] = TextFunction.LEFT;
        retval[116] = TextFunction.RIGHT;
        retval[117] = TextFunction.EXACT;
        retval[118] = TextFunction.TRIM;
        retval[119] = new Replace();
        retval[120] = new Substitute();
        retval[121] = new Code();

        retval[124] = TextFunction.FIND;
        // 125: CELL

        retval[126] = LogicalFunction.ISERR;
        retval[127] = LogicalFunction.ISTEXT;
        retval[128] = LogicalFunction.ISNUMBER;
        retval[129] = LogicalFunction.ISBLANK;
        retval[130] = new T();
        retval[131] = new N();
        retval[140] = new DateValue();
        retval[141] = new TimeValue();
        retval[142] = DepreciationFunction.SLN;
        retval[143] = DepreciationFunction.SYD;
        retval[144] = DepreciationFunction.DDB;

        retval[FunctionID.INDIRECT] = null; // Indirect.evaluate has different signature

        retval[162] = TextFunction.CLEAN;

        retval[163] = MatrixFunction.MDETERM;
        retval[164] = MatrixFunction.MINVERSE;
        retval[165] = MatrixFunction.MMULT;

        retval[167] = new IPMT();
        retval[168] = new PPMT();
        retval[169] = new Counta();

        retval[183] = AggregateFunction.PRODUCT;
        retval[184] = NumericFunction.FACT;

        retval[189] = new DStarRunner(DStarRunner.DStarAlgorithmEnum.DPRODUCT);
        retval[190] = LogicalFunction.ISNONTEXT;

        retval[193] = AggregateFunction.STDEVP;
        retval[194] = AggregateFunction.VARP;
        retval[195] = new DStarRunner(DStarRunner.DStarAlgorithmEnum.DSTDEVP);
        retval[196] = new DStarRunner(DStarRunner.DStarAlgorithmEnum.DVARP);
        retval[197] = NumericFunction.TRUNC;
        retval[198] = LogicalFunction.ISLOGICAL;
        retval[199] = new DStarRunner(DStarRunner.DStarAlgorithmEnum.DCOUNTA);

        //204: USDOLLAR (YEN in BIFF3)
        // a character only counts as two bytes if the default language of Excel is Chinese, Japanese or Korean
        retval[205] = TextFunction.FIND; // FINDB
        retval[206] = TextFunction.SEARCH; // SEARCHB
        retval[207] = new Replace(); // REPLACEB
        retval[208] = TextFunction.LEFT; // LEFTB
        retval[209] = TextFunction.RIGHT; // RIGHTB
        retval[210] = TextFunction.MID; // MIDB
        retval[211] = TextFunction.LEN; // LENB
        retval[212] = NumericFunction.ROUNDUP;
        retval[213] = NumericFunction.ROUNDDOWN;
        retval[214] = CharacterFunctions.ASC;
        retval[215] = CharacterFunctions.DBCS;
        retval[216] = new Rank();
        retval[219] = new Address();
        retval[220] = new Days360();
        retval[221] = Today::evaluate;
        retval[222] = DepreciationFunction.VDB;

        retval[227] = AggregateFunction.MEDIAN;
        retval[228] = new Sumproduct();
        retval[229] = NumericFunction.SINH;
        retval[230] = NumericFunction.COSH;
        retval[231] = NumericFunction.TANH;
        retval[232] = NumericFunction.ASINH;
        retval[233] = NumericFunction.ACOSH;
        retval[234] = NumericFunction.ATANH;
        retval[235] = new DStarRunner(DStarRunner.DStarAlgorithmEnum.DGET);

        // 244: INFO

        retval[247] = DepreciationFunction.DB;
        retval[252] = Frequency.instance;

        retval[FunctionID.EXTERNAL_FUNC] = null; // ExternalFunction is a FreeRefFunction, nominally 255

        retval[261] = new Errortype();

        retval[269] = AggregateFunction.AVEDEV;
        retval[270] = DistributionFunctions.BETADIST;
        retval[271] = DistributionFunctions.GAMMALN;
        retval[272] = DistributionFunctions.BETA_INV;
        retval[273] = DistributionFunctions.BINOM_DIST;
        retval[274] = DistributionFunctions.CHISQ_DIST_RT;
        retval[275] = DistributionFunctions.CHISQ_INV_RT;
        retval[276] = NumericFunction.COMBIN;
        retval[277] = DistributionFunctions.CONFIDENCE_NORM;
        retval[278] = DistributionFunctions.BINOM_INV;
        retval[279] = NumericFunction.EVEN;
        retval[280] = DistributionFunctions.EXPON_DIST;
        retval[281] = DistributionFunctions.F_DIST_RT;
        retval[282] = DistributionFunctions.F_INV_RT;
        retval[283] = DistributionFunctions.FISHER;
        retval[284] = DistributionFunctions.FISHERINV;
        retval[285] = NumericFunction.FLOOR;
        retval[286] = DistributionFunctions.GAMMA_DIST;
        retval[287] = DistributionFunctions.GAMMA_INV;
        retval[288] = NumericFunction.CEILING;
        retval[289] = DistributionFunctions.HYPGEOMDIST;
        retval[290] = DistributionFunctions.LOGNORMDIST;
        retval[291] = DistributionFunctions.LOGNORM_INV;
        retval[292] = DistributionFunctions.NEGBINOMDIST;
        retval[293] = NormDist.instance;
        retval[294] = NormSDist.instance;
        retval[295] = NormInv.instance;
        retval[296] = NormSInv.instance;
        retval[297] = Standardize.instance;
        retval[298] = NumericFunction.ODD;
        retval[299] = DistributionFunctions.PERMUT;
        retval[300] = NumericFunction.POISSON;
        retval[301] = TDist.instance;
        retval[302] = DistributionFunctions.WEIBULL_DIST;
        retval[303] = new Sumxmy2();
        retval[304] = new Sumx2my2();
        retval[305] = new Sumx2py2();
        retval[306] = SampleFunctions.CHISQ_TEST;
        retval[307] = Correl.instance;
        retval[308] = Covar.instanceP;
        retval[309] = Forecast.instance;
        retval[310] = SampleFunctions.F_TEST;
        retval[311] = new Intercept();
        retval[312] = Correl.instance;
        retval[313] = SampleFunctions.RSQ;
        retval[314] = SampleFunctions.STEYX;
        retval[315] = new Slope();
        retval[316] = SampleFunctions.T_TEST;
        retval[317] = SampleFunctions.PROB;
        retval[318] = AggregateFunction.DEVSQ;
        retval[319] = AggregateFunction.GEOMEAN;
        retval[320] = AggregateFunction.HARMEAN;
        retval[321] = AggregateFunction.SUMSQ;
        retval[322] = AggregateFunction.KURT;
        retval[323] = AggregateFunction.SKEW;
        retval[324] = SampleFunctions.Z_TEST;
        retval[325] = AggregateFunction.LARGE;
        retval[326] = AggregateFunction.SMALL;
        retval[327] = SampleFunctions.QUARTILE_INC;
        retval[328] = AggregateFunction.PERCENTILE;
        retval[329] = PercentRank.instance;
        retval[330] = new Mode();
        retval[331] = SampleFunctions.TRIMMEAN;
        retval[332] = DistributionFunctions.T_INV_2T;

        retval[336] = TextFunction.CONCATENATE;
        retval[337] = NumericFunction.POWER;

        retval[342] = NumericFunction.RADIANS;
        retval[343] = NumericFunction.DEGREES;
        retval[344] = new Subtotal();
        retval[345] = new Sumif();
        retval[346] = new Countif();
        retval[347] = new Countblank();

        retval[350] = DepreciationFunction.ISPMT;
        retval[351] = new DateDif();
        // 352: DATESTRING
        // 353: NUMBERSTRING
        retval[354] = new Roman();

        // 358: GETPIVOTDATA
        retval[359] = new Hyperlink();
        // 360: PHONETIC
        retval[361] = AggregateFunction.AVERAGEA;
        retval[362] = MinaMaxa.MAXA;
        retval[363] = MinaMaxa.MINA;
        retval[364] = AggregateFunction.STDEVPA;
        retval[365] = AggregateFunction.VARPA;
        retval[366] = AggregateFunction.STDEVA;
        retval[367] = AggregateFunction.VARA;

        for (int i = 0; i < retval.length; i++) {
            Function f = retval[i];
            if (f == null) {
                FunctionMetadata fm = FunctionMetadataRegistry.getFunctionByIndex(i);
                if (fm == null) {
                    continue;
                }
                retval[i] = new NotImplementedFunction(fm.getName());
            }
        }
        return retval;
    }
    /**
     * @return <code>null</code> if the specified functionIndex is for INDIRECT() or any external (add-in) function.
     */
    public static Function getBasicFunction(int functionIndex) {
        // check for 'free ref' functions first
        switch (functionIndex) {
        case FunctionID.INDIRECT:
        case FunctionID.EXTERNAL_FUNC:
            return null;
        }
        // else - must be plain function
        Function result = functions.get(functionIndex);
        if (result == null) {
            throw new NotImplementedException("FuncIx=" + functionIndex);
        }
        return result;
    }

    /**
     * Like {@link #getBasicFunction(int)}, but answers {@code null} instead of throwing for a
     * function that is not implemented (or for an unknown index), so callers that only want to
     * inspect a function do not pay for an exception.
     *
     * @return the function, or {@code null} for the 'free ref' functions, unimplemented functions
     * and out-of-range indexes
     * @since 6.0.0
     */
    public static Function getBasicFunctionOrNull(int functionIndex) {
        if (functionIndex < 0 || functionIndex >= functions.length()) {
            return null;
        }
        switch (functionIndex) {
        case FunctionID.INDIRECT:
        case FunctionID.EXTERNAL_FUNC:
            return null;
        }
        return functions.get(functionIndex);
    }

    /**
     * Register a new function in runtime.
     *
     * @param name  the function name
     * @param func  the function to register
     * @throws IllegalArgumentException if the function is unknown or already  registered.
     * @since 3.8 beta6
     */
    public static void registerFunction(String name, Function func){
        registerFunction(name, func, false);
    }

    /**
     * Register a new function in runtime, or replace the implementation of one.
     * <ul>
     *   <li>This affects all the workbooks of the JVM. Register functions before evaluating formulas, as
     *   the results that an evaluator has cached do not change.</li>
     *   <li>The number of arguments that a function accepts cannot be changed.</li>
     *   <li>IF, CHOOSE and INDIRECT cannot be replaced, as formulas that use them are not
     *   evaluated by calling a {@link Function}.</li>
     *   <li>Functions that do the work of another one, as SUBTOTAL does that of SUM, do not call its
     *   replacement.</li>
     * </ul>
     *
     * @param name  the function name
     * @param func  the function to register
     * @param force force registration even if the function is already registered or POI implements it
     * @throws IllegalArgumentException if the function is unknown, cannot be replaced, or is already registered
     *      (and {@code force} is not true).
     * @since 6.1.0
     */
    public static void registerFunction(String name, Function func, boolean force){
        if (func == null) {
            throw new IllegalArgumentException("func must not be null");
        }
        FunctionMetadata metaData = getMetadata(name);
        if(metaData == null) {
            if(AnalysisToolPak.isATPFunction(name)) {
                throw new IllegalArgumentException(name + " is a function from the Excel Analysis Toolpack. " +
                        "Use AnalysisToolpack.registerFunction(String name, FreeRefFunction func) instead.");
            }

            throw new IllegalArgumentException("Unknown function: " + name);
        }

        int idx = metaData.getIndex();
        switch (idx) {
            case FunctionID.IF:
            case FunctionID.CHOOSE:
            case FunctionID.INDIRECT:
            case FunctionID.EXTERNAL_FUNC:
                // the evaluator would ignore the function
                throw new IllegalArgumentException("POI already implements " + name +
                        ". Its implementation cannot be replaced");
        }
        if (functions.get(idx) instanceof NotImplementedFunction) {
            functions.set(idx, func);
        } else if (force) {
            LOG.info("POI already implements {}. You are overriding the implementation.", name);
            functions.set(idx, func);
        } else {
            throw new IllegalArgumentException("POI already implements " + name +
                    ". You cannot override POI's implementations of Excel functions");
        }
    }

    /**
     * @return <code>null</code> if the name is not that of one of {@link #functions}
     */
    private static FunctionMetadata getMetadata(String name) {
        FunctionMetadata metaData = FunctionMetadataRegistry.getFunctionByName(name);
        if (metaData == null || metaData.getIndex() >= functions.length()) {
            return null;
        }
        // the functions of the Cetab have indexes of their own, which are those of other functions here
        FunctionMetadata atIndex = FunctionMetadataRegistry.getFunctionByIndex(metaData.getIndex());
        return atIndex != null && atIndex.getName().equals(metaData.getName()) ? metaData : null;
    }

    /**
     * Returns a collection of function names implemented by POI.
     *
     * @return an array of supported functions
     * @since 3.8 beta6
     */
    public static Collection<String> getSupportedFunctionNames() {
        Collection<String> lst = new TreeSet<>();
        for (int i = 0; i < functions.length(); i++) {
            Function func = functions.get(i);
            FunctionMetadata metaData = FunctionMetadataRegistry.getFunctionByIndex(i);
            if (func != null && !(func instanceof NotImplementedFunction)) {
                lst.add(metaData.getName());
            }
        }
        lst.add("INDIRECT"); // INDIRECT is a special case
        return Collections.unmodifiableCollection(lst);
    }

    /**
     * Returns an array of function names NOT implemented by POI.
     *
     * @return an array of not supported functions
     * @since 3.8 beta6
     */
    public static Collection<String> getNotSupportedFunctionNames() {
        Collection<String> lst = new TreeSet<>();
        for (int i = 0; i < functions.length(); i++) {
            Function func = functions.get(i);
            if ((func instanceof NotImplementedFunction)) {
                FunctionMetadata metaData = FunctionMetadataRegistry.getFunctionByIndex(i);
                lst.add(metaData.getName());
            }
        }
        lst.remove("INDIRECT"); // INDIRECT is a special case
        return Collections.unmodifiableCollection(lst);
    }
}
