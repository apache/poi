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

package org.apache.poi.ss.formula.atp;

import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ss.formula.OperationEvaluationContext;
import org.apache.poi.ss.formula.eval.NotImplementedFunctionException;
import org.apache.poi.ss.formula.eval.ValueEval;
import org.apache.poi.ss.formula.function.FunctionMetadata;
import org.apache.poi.ss.formula.function.FunctionMetadataRegistry;
import org.apache.poi.ss.formula.functions.*;
import org.apache.poi.ss.formula.udf.UDFFinder;
import org.apache.poi.util.Internal;

/**
 * Analysis Toolpack Function Definitions
 */
public final class AnalysisToolPak implements UDFFinder {

    public static final UDFFinder instance = new AnalysisToolPak();

    private static final Logger LOG = PoiLogManager.getLogger(AnalysisToolPak.class);

    private static final class NotImplemented implements FreeRefFunction {
        private final String _functionName;

        public NotImplemented(String functionName) {
            _functionName = functionName;
        }

        public ValueEval evaluate(ValueEval[] args, OperationEvaluationContext ec) {
            throw new NotImplementedFunctionException(_functionName);
        }
    }

    private final Map<String, FreeRefFunction> _functionsByName = createFunctionsMap();

    private AnalysisToolPak() {
        // enforce singleton
    }

    public FreeRefFunction findFunction(String name) {
        return _functionsByName.get(toKey(name));
    }

    private static String toKey(String name) {
        // functions that are available in Excel 2007+ have a prefix _xlfn.
        // if you save such a .xlsx workbook as .xls
        final String prefix = "_xlfn.";
        // case-sensitive
        if(name.startsWith(prefix)) name = name.substring(prefix.length());
        // and some worksheet functions, like FILTER, also _xlws.
        final String worksheetPrefix = "_xlws.";
        if(name.startsWith(worksheetPrefix)) name = name.substring(worksheetPrefix.length());

        return name.toUpperCase(Locale.ROOT);
    }

    private Map<String, FreeRefFunction> createFunctionsMap() {
        Map<String, FreeRefFunction> m = new ConcurrentHashMap<>();

        r(m, "ACCRINT", SecurityFunctions.ACCRINT);
        r(m, "ACCRINTM", SecurityFunctions.ACCRINTM);
        r(m, "ACOT", EngineeringFunctions.ACOT);
        r(m, "ACOTH", EngineeringFunctions.ACOTH);
        r(m, "AGGREGATE", Aggregate.instance);
        r(m, "AMORDEGRC", CashFlowFunctions.AMORDEGRC);
        r(m, "AMORLINC", CashFlowFunctions.AMORLINC);
        r(m, "ARABIC", BaseFunctions.ARABIC);
        r(m, "ARRAYTOTEXT", ToTextFunctions.ARRAYTOTEXT);
        r(m, "AVERAGEIF", AverageIf.instance);
        r(m, "AVERAGEIFS", Averageifs.instance);
        r(m, "BAHTTEXT", null);
        r(m, "BASE", BaseFunctions.BASE);
        r(m, "BESSELI", BesselFunctions.BESSELI);
        r(m, "BESSELJ", BesselJ.instance);
        r(m, "BESSELK", BesselFunctions.BESSELK);
        r(m, "BESSELY", BesselFunctions.BESSELY);
        r(m, "BETA.DIST", DistributionFunctions.BETA_DIST);
        r(m, "BETA.INV", DistributionFunctions.BETA_INV);
        r(m, "BIN2DEC", Bin2Dec.instance);
        r(m, "BIN2HEX", BaseFunctions.BIN2HEX);
        r(m, "BIN2OCT", BaseFunctions.BIN2OCT);
        r(m, "BINOM.DIST", DistributionFunctions.BINOM_DIST);
        r(m, "BINOM.DIST.RANGE", DistributionFunctions.BINOM_DIST_RANGE);
        r(m, "BINOM.INV", DistributionFunctions.BINOM_INV);
        r(m, "BITAND", BaseFunctions.BITAND);
        r(m, "BITLSHIFT", BaseFunctions.BITLSHIFT);
        r(m, "BITOR", BaseFunctions.BITOR);
        r(m, "BITRSHIFT", BaseFunctions.BITRSHIFT);
        r(m, "BITXOR", BaseFunctions.BITXOR);
        r(m, "CHISQ.DIST", DistributionFunctions.CHISQ_DIST);
        r(m, "CHISQ.DIST.RT", DistributionFunctions.CHISQ_DIST_RT);
        r(m, "CHISQ.INV", DistributionFunctions.CHISQ_INV);
        r(m, "CHISQ.INV.RT", DistributionFunctions.CHISQ_INV_RT);
        r(m, "CHISQ.TEST", SampleFunctions.CHISQ_TEST);
        r(m, "CHOOSECOLS", ArrayShapeFunctions.CHOOSECOLS);
        r(m, "CHOOSEROWS", ArrayShapeFunctions.CHOOSEROWS);
        r(m, "COMBINA", EngineeringFunctions.COMBINA);
        r(m, "COMPLEX", Complex.instance);
        r(m, "CEILING.MATH", CeilingMath.instance);
        r(m, "CEILING.PRECISE", CeilingPrecise.instance);
        r(m, "CONCAT", TextFunction.CONCAT);
        r(m, "CONFIDENCE.NORM", DistributionFunctions.CONFIDENCE_NORM);
        r(m, "CONFIDENCE.T", DistributionFunctions.CONFIDENCE_T);
        r(m, "CONVERT", Convert.CONVERT);
        r(m, "COT", EngineeringFunctions.COT);
        r(m, "COTH", EngineeringFunctions.COTH);
        r(m, "COUNTIFS", Countifs.instance);
        r(m, "COUPDAYBS", SecurityFunctions.COUPDAYBS);
        r(m, "COUPDAYS", SecurityFunctions.COUPDAYS);
        r(m, "COUPDAYSNC", SecurityFunctions.COUPDAYSNC);
        r(m, "COUPNCD", SecurityFunctions.COUPNCD);
        r(m, "COUPNUM", SecurityFunctions.COUPNUM);
        r(m, "COUPPCD", SecurityFunctions.COUPPCD);
        r(m, "COVARIANCE.P", Covar.instanceP);
        r(m, "COVARIANCE.S", Covar.instanceS);
        r(m, "CSC", EngineeringFunctions.CSC);
        r(m, "CSCH", EngineeringFunctions.CSCH);
        r(m, "CUBEKPIMEMBER", null);
        r(m, "CUBEMEMBER", null);
        r(m, "CUBEMEMBERPROPERTY", null);
        r(m, "CUBERANKEDMEMBER", null);
        r(m, "CUBESET", null);
        r(m, "CUBESETCOUNT", null);
        r(m, "CUBEVALUE", null);
        r(m, "CUMIPMT", CashFlowFunctions.CUMIPMT);
        r(m, "CUMPRINC", CashFlowFunctions.CUMPRINC);
        r(m, "DAYS", Days.instance);
        r(m, "DEC2BIN", Dec2Bin.instance);
        r(m, "DEC2HEX", Dec2Hex.instance);
        r(m, "DEC2OCT", BaseFunctions.DEC2OCT);
        r(m, "DECIMAL", BaseFunctions.DECIMAL);
        r(m, "DELTA", Delta.instance);
        r(m, "DISC", SecurityFunctions.DISC);
        r(m, "DOLLARDE", DollarDe.instance);
        r(m, "DOLLARFR", DollarFr.instance);
        r(m, "DROP", ArrayShapeFunctions.DROP);
        r(m, "DURATION", SecurityFunctions.DURATION);
        r(m, "EDATE", EDate.instance);
        r(m, "EFFECT", CashFlowFunctions.EFFECT);
        r(m, "EOMONTH", EOMonth.instance);
        r(m, "ERF", DistributionFunctions.ERF);
        r(m, "ERF.PRECISE", DistributionFunctions.ERF_PRECISE);
        r(m, "ERFC", DistributionFunctions.ERFC);
        r(m, "ERFC.PRECISE", DistributionFunctions.ERFC);
        r(m, "EXPAND", ArrayShapeFunctions.EXPAND);
        r(m, "EXPON.DIST", DistributionFunctions.EXPON_DIST);
        r(m, "F.DIST", DistributionFunctions.F_DIST);
        r(m, "F.DIST.RT", DistributionFunctions.F_DIST_RT);
        r(m, "F.INV", DistributionFunctions.F_INV);
        r(m, "F.INV.RT", DistributionFunctions.F_INV_RT);
        r(m, "F.TEST", SampleFunctions.F_TEST);
        r(m, "FACTDOUBLE", FactDouble.instance);
        r(m, "FLOOR.MATH", FloorMath.instance);
        r(m, "FLOOR.PRECISE", FloorPrecise.instance);
        r(m, "FILTER", FilterFunction.instance);
        r(m, "FORECAST.LINEAR", Forecast.instance);
        r(m, "FVSCHEDULE", CashFlowFunctions.FVSCHEDULE);
        r(m, "GAMMA", DistributionFunctions.GAMMA);
        r(m, "GAMMA.DIST", DistributionFunctions.GAMMA_DIST);
        r(m, "GAMMA.INV", DistributionFunctions.GAMMA_INV);
        r(m, "GAMMALN.PRECISE", DistributionFunctions.GAMMALN);
        r(m, "GAUSS", DistributionFunctions.GAUSS);
        r(m, "GCD", Gcd.instance);
        r(m, "GESTEP", EngineeringFunctions.GESTEP);
        r(m, "HEX2BIN", BaseFunctions.HEX2BIN);
        r(m, "HEX2DEC", Hex2Dec.instance);
        r(m, "HEX2OCT", BaseFunctions.HEX2OCT);
        r(m, "HSTACK", ArrayShapeFunctions.HSTACK);
        r(m, "HYPGEOM.DIST", DistributionFunctions.HYPGEOM_DIST);
        r(m, "IFERROR", IfError.instance);
        r(m, "IFNA", IfNa.instance);
        r(m, "IFS", Ifs.instance);
        r(m, "IMABS", ComplexFunctions.IMABS);
        r(m, "IMAGINARY", Imaginary.instance);
        r(m, "IMARGUMENT", ComplexFunctions.IMARGUMENT);
        r(m, "IMCONJUGATE", ComplexFunctions.IMCONJUGATE);
        r(m, "IMCOS", ComplexFunctions.IMCOS);
        r(m, "IMCOSH", ComplexFunctions.IMCOSH);
        r(m, "IMCOT", ComplexFunctions.IMCOT);
        r(m, "IMCSC", ComplexFunctions.IMCSC);
        r(m, "IMCSCH", ComplexFunctions.IMCSCH);
        r(m, "IMDIV", ComplexFunctions.IMDIV);
        r(m, "IMEXP", ComplexFunctions.IMEXP);
        r(m, "IMLN", ComplexFunctions.IMLN);
        r(m, "IMLOG10", ComplexFunctions.IMLOG10);
        r(m, "IMLOG2", ComplexFunctions.IMLOG2);
        r(m, "IMPOWER", ComplexFunctions.IMPOWER);
        r(m, "IMPRODUCT", ComplexFunctions.IMPRODUCT);
        r(m, "IMREAL", ImReal.instance);
        r(m, "IMSEC", ComplexFunctions.IMSEC);
        r(m, "IMSECH", ComplexFunctions.IMSECH);
        r(m, "IMSIN", ComplexFunctions.IMSIN);
        r(m, "IMSINH", ComplexFunctions.IMSINH);
        r(m, "IMSQRT", ComplexFunctions.IMSQRT);
        r(m, "IMSUB", ComplexFunctions.IMSUB);
        r(m, "IMSUM", ComplexFunctions.IMSUM);
        r(m, "IMTAN", ComplexFunctions.IMTAN);
        r(m, "INTRATE", SecurityFunctions.INTRATE);
        r(m, "ISEVEN", ParityFunction.IS_EVEN);
        r(m, "ISO.CEILING", CeilingPrecise.instance);
        r(m, "ISODD", ParityFunction.IS_ODD);
        r(m, "ISOWEEKNUM", WeekNum.ISOWEEKNUM);
        r(m, "JIS", builtIn(CharacterFunctions.DBCS));
        r(m, "LCM", Lcm.instance);
        r(m, "LOGNORM.DIST", DistributionFunctions.LOGNORM_DIST);
        r(m, "LOGNORM.INV", DistributionFunctions.LOGNORM_INV);
        r(m, "MAXIFS", Maxifs.instance);
        r(m, "MDURATION", SecurityFunctions.MDURATION);
        r(m, "MINIFS", Minifs.instance);
        r(m, "MODE.MULT", Mode.MULT);
        r(m, "MODE.SNGL", builtIn(new Mode()));
        r(m, "MROUND", MRound.instance);
        r(m, "MULTINOMIAL", EngineeringFunctions.MULTINOMIAL);
        r(m, "MUNIT", EngineeringFunctions.MUNIT);
        r(m, "NEGBINOM.DIST", DistributionFunctions.NEGBINOM_DIST);
        r(m, "NETWORKDAYS", NetworkdaysFunction.instance);
        r(m, "NETWORKDAYS.INTL", NetworkdaysFunction.INTL);
        r(m, "NOMINAL", CashFlowFunctions.NOMINAL);
        r(m, "NORM.DIST", NormDist.instance);
        r(m, "NORM.S.DIST", NormSDist.instance);
        r(m, "NORM.INV", NormInv.instance);
        r(m, "NORM.S.INV", NormSInv.instance);
        r(m, "NUMBERVALUE", NumberValueFunction.instance);
        r(m, "OCT2BIN", BaseFunctions.OCT2BIN);
        r(m, "OCT2DEC", Oct2Dec.instance);
        r(m, "OCT2HEX", BaseFunctions.OCT2HEX);
        r(m, "ODDFPRICE", SecurityFunctions.ODDFPRICE);
        r(m, "ODDFYIELD", SecurityFunctions.ODDFYIELD);
        r(m, "ODDLPRICE", SecurityFunctions.ODDLPRICE);
        r(m, "ODDLYIELD", SecurityFunctions.ODDLYIELD);
        r(m, "PDURATION", CashFlowFunctions.PDURATION);
        r(m, "PERCENTILE.EXC", SampleFunctions.PERCENTILE_EXC);
        r(m, "PERCENTILE.INC", SampleFunctions.PERCENTILE_INC);
        r(m, "PERCENTRANK.EXC", PercentRankExcFunction.instance);
        r(m, "PERCENTRANK.INC", PercentRankIncFunction.instance);
        r(m, "PERMUTATIONA", DistributionFunctions.PERMUTATIONA);
        r(m, "PHI", DistributionFunctions.PHI);
        r(m, "POISSON.DIST", Poisson.instance);
        r(m, "PRICE", SecurityFunctions.PRICE);
        r(m, "PRICEDISC", SecurityFunctions.PRICEDISC);
        r(m, "PRICEMAT", SecurityFunctions.PRICEMAT);
        r(m, "QUARTILE.EXC", SampleFunctions.QUARTILE_EXC);
        r(m, "QUARTILE.INC", SampleFunctions.QUARTILE_INC);
        r(m, "QUOTIENT", Quotient.instance);
        r(m, "RANDBETWEEN", RandBetween.instance);
        r(m, "RANK.AVG", builtIn(Rank.AVG));
        r(m, "RANK.EQ", builtIn(new Rank()));
        r(m, "RECEIVED", SecurityFunctions.RECEIVED);
        r(m, "RRI", CashFlowFunctions.RRI);
        r(m, "RTD", null);
        r(m, "SEC", EngineeringFunctions.SEC);
        r(m, "SECH", EngineeringFunctions.SECH);
        r(m, "SERIESSUM", EngineeringFunctions.SERIESSUM);
        r(m, "SHEET", Sheet.instance);
        r(m, "SINGLE", Single.instance);
        r(m, "SKEW.P", builtIn(AggregateFunction.SKEW_P));
        r(m, "SQRTPI", Sqrtpi.instance);
        r(m, "STDEV.S", Stdevs.instance);
        r(m, "STDEV.P", Stdevp.instance);
        r(m, "SUMIFS", Sumifs.instance);
        r(m, "SWITCH", Switch.instance);
        r(m, "T.INV", DistributionFunctions.T_INV);
        r(m, "T.INV.2T", DistributionFunctions.T_INV_2T);
        r(m, "T.TEST", SampleFunctions.T_TEST);
        r(m, "TAKE", ArrayShapeFunctions.TAKE);
        r(m, "TBILLEQ", SecurityFunctions.TBILLEQ);
        r(m, "TBILLPRICE", SecurityFunctions.TBILLPRICE);
        r(m, "TBILLYIELD", SecurityFunctions.TBILLYIELD);
        r(m, "T.DIST", TDistLt.instance);
        r(m, "T.DIST.2T", TDist2t.instance);
        r(m, "T.DIST.RT", TDistRt.instance);
        r(m, "TEXTAFTER", DelimiterFunctions.TEXTAFTER);
        r(m, "TEXTBEFORE", DelimiterFunctions.TEXTBEFORE);
        r(m, "TEXTJOIN", TextJoinFunction.instance);
        r(m, "TEXTSPLIT", DelimiterFunctions.TEXTSPLIT);
        r(m, "TOCOL", ArrayShapeFunctions.TOCOL);
        r(m, "TOROW", ArrayShapeFunctions.TOROW);
        r(m, "UNICHAR", CharacterFunctions.UNICHAR);
        r(m, "UNICODE", CharacterFunctions.UNICODE);
        r(m, "VALUETOTEXT", ToTextFunctions.VALUETOTEXT);
        r(m, "VSTACK", ArrayShapeFunctions.VSTACK);
        r(m, "WEEKNUM", WeekNum.instance);
        r(m, "WEIBULL.DIST", DistributionFunctions.WEIBULL_DIST);
        r(m, "WORKDAY", WorkdayFunction.instance);
        r(m, "WORKDAY.INTL", WorkdayIntlFunction.instance);
        r(m, "WRAPCOLS", ArrayShapeFunctions.WRAPCOLS);
        r(m, "WRAPROWS", ArrayShapeFunctions.WRAPROWS);
        r(m, "XIRR", CashFlowFunctions.XIRR);
        r(m, "XLOOKUP", XLookupFunction.instance);
        r(m, "XMATCH", XMatchFunction.instance);
        r(m, "XNPV", CashFlowFunctions.XNPV);
        r(m, "XOR", builtIn(BooleanFunction.XOR));
        r(m, "YEARFRAC", YearFrac.instance);
        r(m, "YIELD", SecurityFunctions.YIELD);
        r(m, "YIELDDISC", SecurityFunctions.YIELDDISC);
        r(m, "YIELDMAT", SecurityFunctions.YIELDMAT);
        r(m, "VAR.S", Vars.instance);
        r(m, "VAR.P", Varp.instance);
        r(m, "Z.TEST", SampleFunctions.Z_TEST);

        return m;
    }

    private static FreeRefFunction builtIn(Function function) {
        return (args, ec) -> function.evaluate(args, ec.getRowIndex(), ec.getColumnIndex());
    }

    private static void r(Map<String, FreeRefFunction> m, String functionName, FreeRefFunction pFunc) {
        FreeRefFunction func = pFunc == null ? new NotImplemented(functionName) : pFunc;
        m.put(functionName, func);
    }

    /**
     * The functions that Excel evaluates once for each value of an array, also if it is a range of cells. The functions
     * of the original Analysis ToolPak, such as EDATE, do not take ranges.
     */
    private static final Set<String> FUNCTIONS_OF_SINGLE_VALUES = Set.of(
            "ACOT", "ACOTH", "ARABIC", "BASE", "BETA.DIST", "BETA.INV", "BINOM.DIST", "BINOM.INV", "BITAND",
            "BITLSHIFT", "BITOR", "BITRSHIFT", "BITXOR", "CEILING.MATH", "CEILING.PRECISE", "CHISQ.DIST",
            "CHISQ.DIST.RT", "CHISQ.INV", "CHISQ.INV.RT", "COMBINA", "CONFIDENCE.NORM", "CONFIDENCE.T", "COT",
            "COTH", "CSC", "CSCH", "DAYS", "DECIMAL", "ERF.PRECISE", "ERFC.PRECISE", "EXPON.DIST", "F.DIST",
            "F.DIST.RT", "F.INV", "F.INV.RT", "FLOOR.MATH", "FLOOR.PRECISE", "GAMMA", "GAMMA.DIST", "GAMMA.INV",
            "GAMMALN.PRECISE", "GAUSS", "HYPGEOM.DIST", "IFERROR", "IFNA", "ISO.CEILING", "ISOWEEKNUM",
            "LOGNORM.DIST", "LOGNORM.INV", "NEGBINOM.DIST", "NORM.DIST", "NORM.INV", "NORM.S.DIST",
            "NORM.S.INV", "NUMBERVALUE", "PDURATION", "PERMUTATIONA", "PHI", "POISSON.DIST", "RRI", "SEC",
            "SECH", "T.DIST", "T.DIST.2T", "T.DIST.RT", "T.INV", "T.INV.2T",
            "UNICHAR", "UNICODE", "WEIBULL.DIST");

    /**
     * @param function the function that has this name, which may not be POI's one
     * @return whether it is a function of POI whose arguments all have to be single values, so that it is evaluated
     * once for each value of an array
     */
    @Internal
    public static boolean isFunctionOfSingleValues(String name, FreeRefFunction function) {
        return FUNCTIONS_OF_SINGLE_VALUES.contains(toKey(name)) && instance.findFunction(name) == function;
    }

    public static boolean isATPFunction(String name){
        AnalysisToolPak inst = (AnalysisToolPak)instance;
        return inst._functionsByName.containsKey(toKey(name));
    }

    /**
     * Returns a collection of ATP function names implemented by POI.
     *
     * @return an array of supported functions
     * @since 3.8 beta6
     */
    public static Collection<String> getSupportedFunctionNames(){
        AnalysisToolPak inst = (AnalysisToolPak)instance;
        Collection<String> lst = new TreeSet<>();
        for(Map.Entry<String, FreeRefFunction> me : inst._functionsByName.entrySet()){
            FreeRefFunction func = me.getValue();
            if(func != null && !(func instanceof NotImplemented)){
                lst.add(me.getKey());
            }
        }
        return Collections.unmodifiableCollection(lst);
    }

    /**
     * Returns a collection of ATP function names NOT implemented by POI.
     *
     * @return an array of not supported functions
     * @since 3.8 beta6
     */
    public static Collection<String> getNotSupportedFunctionNames(){
        AnalysisToolPak inst = (AnalysisToolPak)instance;
        Collection<String> lst = new TreeSet<>();
        for(Map.Entry<String, FreeRefFunction> me : inst._functionsByName.entrySet()){
            FreeRefFunction func = me.getValue();
            if (func instanceof NotImplemented) {
                lst.add(me.getKey());
            }
        }
        return Collections.unmodifiableCollection(lst);
    }

    /**
     * Register an ATP function in runtime.
     *
     * @param name  the function name
     * @param func  the function to register
     * @throws IllegalArgumentException if the function is unknown or already registered.
     * @since 3.8 beta6
     */
    public static void registerFunction(String name, FreeRefFunction func) {
        registerFunction(name, func, false);
    }

    /**
     * Register an ATP function in runtime.
     * <p>
     * This affects all the workbooks of the JVM. Register functions before evaluating formulas, as the
     * results that an evaluator has cached do not change.
     *
     * @param name  the function name
     * @param func  the function to register; <code>null</code> removes a function
     * @param force force registration even if the function is already registered or unknown to POI
     * @throws IllegalArgumentException if the function is unknown or already registered (and `force` is not true).
     * @since 5.5.0
     */
    public static void registerFunction(String name, FreeRefFunction func, boolean force) {
        AnalysisToolPak inst = (AnalysisToolPak)instance;
        if (force) {
            // Excel regularly adds new functions, so the ones registered in POI
            // can be well out of date - allow users who know what they are doing
            // to force their update
        } else if(!isATPFunction(name)) {
            FunctionMetadata metaData = FunctionMetadataRegistry.getFunctionByName(name);
            if(metaData != null) {
                throw new IllegalArgumentException(name + " is a built-in Excel function. " +
                        "Use FunctionEval.registerFunction(String name, Function func) instead.");
            }

            throw new IllegalArgumentException(name + " is not a function from the Excel Analysis Toolpack.");
        }

        FreeRefFunction f = inst.findFunction(name);
        if(f != null && !(f instanceof NotImplemented)) {
            if (force) {
                LOG.info("POI already implements " + name +
                        ". You are overriding the implementation.");
            } else {
                throw new IllegalArgumentException("POI already implements " + name +
                        ". You cannot override POI's implementations of Excel functions");
            }
        }

        if (func == null) {
            inst._functionsByName.remove(toKey(name));
        } else {
            inst._functionsByName.put(toKey(name), func);
        }
    }

}
