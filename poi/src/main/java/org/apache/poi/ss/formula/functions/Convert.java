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

import static org.apache.poi.ss.formula.functions.EngineeringArgs.numberFunction;

import java.util.HashMap;
import java.util.Map;

import org.apache.poi.ss.formula.eval.ErrorEval;
import org.apache.poi.ss.formula.eval.EvaluationException;

/**
 * CONVERT, which converts a number from one unit to another.
 *
 * @since 6.1.0
 */
public final class Convert {

    private enum Category {
        MASS, DISTANCE, TIME, PRESSURE, FORCE, ENERGY, POWER, MAGNETISM, TEMPERATURE, VOLUME, AREA, INFORMATION, SPEED
    }

    /**
     * @param factor the number of the base units of the category in this unit
     * @param offset what to add to a temperature before applying the factor, which makes it one in degrees Celsius
     */
    private record Unit(Category category, double factor, double offset) {
    }

    /** the names of the units, without those that only have a prefix */
    private static final Map<String, Unit> UNITS = new HashMap<>();
    /** the units that may have a prefix, and the power of the prefix in it, which is 2 for square metres */
    private static final Map<String, Integer> METRIC = new HashMap<>();
    private static final Map<String, Double> METRIC_PREFIXES = new HashMap<>();
    private static final Map<String, Double> BINARY_PREFIXES = new HashMap<>();

    private static final double INCH = 0.0254;
    private static final double FOOT = 0.3048;
    private static final double YARD = 0.9144;
    private static final double MILE = 1609.344;
    private static final double NAUTICAL_MILE = 1852;
    private static final double SURVEY_MILE = 6336000 / 3937.0;
    private static final double LIGHT_YEAR = 9460730472580800.0;
    private static final double POINT = INCH / 72;
    private static final double ANGSTROM = 1e-10;
    private static final double POUND = 453.59237;
    private static final double POUND_FORCE = 4.4482216152605;
    private static final double HORSEPOWER = 550 * FOOT * POUND_FORCE;
    private static final double HOUR = 3600;
    /** in litres */
    private static final double CUBIC_INCH = 0.016387064;
    private static final double GALLON = 231 * CUBIC_INCH;
    private static final double UK_GALLON = 4.54609;

    static {
        metric(Category.MASS, 1, "g");
        unit(Category.MASS, POUND, "lbm");
        unit(Category.MASS, POUND / 16, "ozm");
        unit(Category.MASS, POUND / 7000, "grain");
        unit(Category.MASS, POUND * 100, "cwt", "shweight");
        unit(Category.MASS, POUND * 112, "uk_cwt", "lcwt", "hweight");
        unit(Category.MASS, POUND * 14, "stone");
        unit(Category.MASS, POUND * 2000, "ton");
        unit(Category.MASS, POUND * 2240, "uk_ton", "LTON", "brton");
        unit(Category.MASS, POUND * 9.80665 / FOOT, "sg");
        // Excel has the values of 2006 for this and for the electronvolt
        metric(Category.MASS, 1.660538782e-24, "u");

        metric(Category.DISTANCE, 1, "m");
        unit(Category.DISTANCE, MILE, "mi");
        unit(Category.DISTANCE, NAUTICAL_MILE, "Nmi");
        unit(Category.DISTANCE, INCH, "in");
        unit(Category.DISTANCE, FOOT, "ft");
        unit(Category.DISTANCE, YARD, "yd");
        metric(Category.DISTANCE, ANGSTROM, "ang");
        unit(Category.DISTANCE, 45 * INCH, "ell");
        metric(Category.DISTANCE, LIGHT_YEAR, "ly");
        metric(Category.DISTANCE, 149597870700.0 * 648000 / Math.PI, "parsec", "pc");
        unit(Category.DISTANCE, POINT, "Picapt", "Pica");
        unit(Category.DISTANCE, INCH / 6, "pica");
        unit(Category.DISTANCE, SURVEY_MILE, "survey_mi");

        unit(Category.TIME, 365.25 * 24 * HOUR, "yr");
        unit(Category.TIME, 24 * HOUR, "day", "d");
        unit(Category.TIME, HOUR, "hr");
        unit(Category.TIME, 60, "mn", "min");
        metric(Category.TIME, 1, "sec", "s");

        metric(Category.PRESSURE, 1, "Pa", "p");
        metric(Category.PRESSURE, 101325, "atm", "at");
        metric(Category.PRESSURE, 133.322, "mmHg");
        unit(Category.PRESSURE, POUND_FORCE / (INCH * INCH), "psi");
        unit(Category.PRESSURE, 101325 / 760.0, "Torr");

        metric(Category.FORCE, 1, "N");
        metric(Category.FORCE, 1e-5, "dyn", "dy");
        unit(Category.FORCE, POUND_FORCE, "lbf");
        metric(Category.FORCE, 0.00980665, "pond");

        metric(Category.ENERGY, 1, "J");
        metric(Category.ENERGY, 1e-7, "e");
        metric(Category.ENERGY, 4.184, "c");
        metric(Category.ENERGY, 4.1868, "cal");
        metric(Category.ENERGY, 1.602176487e-19, "eV", "ev");
        unit(Category.ENERGY, HORSEPOWER * HOUR, "HPh", "hh");
        metric(Category.ENERGY, HOUR, "Wh", "wh");
        unit(Category.ENERGY, FOOT * POUND_FORCE, "flb");
        unit(Category.ENERGY, 1055.05585262, "BTU", "btu");

        unit(Category.POWER, HORSEPOWER, "HP", "h");
        unit(Category.POWER, 75 * 9.80665, "PS");
        metric(Category.POWER, 1, "W", "w");

        metric(Category.MAGNETISM, 1, "T");
        metric(Category.MAGNETISM, 1e-4, "ga");

        // in degrees Celsius
        temperature(0, 1, "C", "cel");
        temperature(-32, 1 / 1.8, "F", "fah");
        temperature(-273.15, 1, "K", "kel");
        temperature(-491.67, 1 / 1.8, "Rank");
        temperature(0, 1.25, "Reau");
        METRIC.put("K", 1);
        METRIC.put("kel", 1);

        unit(Category.VOLUME, GALLON / 768, "tsp");
        unit(Category.VOLUME, 0.005, "tspm");
        unit(Category.VOLUME, GALLON / 256, "tbs");
        unit(Category.VOLUME, GALLON / 128, "oz");
        unit(Category.VOLUME, GALLON / 16, "cup");
        unit(Category.VOLUME, GALLON / 8, "pt", "us_pt");
        unit(Category.VOLUME, UK_GALLON / 8, "uk_pt");
        unit(Category.VOLUME, GALLON / 4, "qt");
        unit(Category.VOLUME, UK_GALLON / 4, "uk_qt");
        unit(Category.VOLUME, GALLON, "gal");
        unit(Category.VOLUME, UK_GALLON, "uk_gal");
        metric(Category.VOLUME, 1, "l", "L", "lt");
        unit(Category.VOLUME, 42 * GALLON, "barrel");
        unit(Category.VOLUME, 2150.42 * CUBIC_INCH, "bushel");
        unit(Category.VOLUME, 100 * 1728 * CUBIC_INCH, "regton", "GRT");
        unit(Category.VOLUME, 40 * 1728 * CUBIC_INCH, "MTON");
        unit(Category.VOLUME, CUBIC_INCH, "in3", "in^3");
        unit(Category.VOLUME, 1728 * CUBIC_INCH, "ft3", "ft^3");
        unit(Category.VOLUME, 46656 * CUBIC_INCH, "yd3", "yd^3");
        unit(Category.VOLUME, cubeInLitres(MILE), "mi3", "mi^3");
        unit(Category.VOLUME, cubeInLitres(NAUTICAL_MILE), "Nmi3", "Nmi^3");
        unit(Category.VOLUME, cubeInLitres(POINT), "Picapt3", "Picapt^3", "Pica3", "Pica^3");
        unit(Category.VOLUME, cubeInLitres(LIGHT_YEAR), "ly3", "ly^3");
        power(Category.VOLUME, 1000, 3, "m3", "m^3");
        power(Category.VOLUME, 1e-27, 3, "ang3", "ang^3");

        unit(Category.AREA, YARD * YARD * 4840, "uk_acre");
        unit(Category.AREA, SURVEY_MILE * SURVEY_MILE / 640, "us_acre");
        metric(Category.AREA, 100, "ar");
        unit(Category.AREA, 10000, "ha");
        unit(Category.AREA, 2500, "Morgen");
        unit(Category.AREA, INCH * INCH, "in2", "in^2");
        unit(Category.AREA, FOOT * FOOT, "ft2", "ft^2");
        unit(Category.AREA, YARD * YARD, "yd2", "yd^2");
        unit(Category.AREA, MILE * MILE, "mi2", "mi^2");
        unit(Category.AREA, NAUTICAL_MILE * NAUTICAL_MILE, "Nmi2", "Nmi^2");
        unit(Category.AREA, POINT * POINT, "Picapt2", "Picapt^2", "Pica2", "Pica^2");
        unit(Category.AREA, LIGHT_YEAR * LIGHT_YEAR, "ly2", "ly^2");
        power(Category.AREA, 1, 2, "m2", "m^2");
        power(Category.AREA, 1e-20, 2, "ang2", "ang^2");

        metric(Category.INFORMATION, 1, "bit");
        metric(Category.INFORMATION, 8, "byte");

        unit(Category.SPEED, 6080 * FOOT / HOUR, "admkn");
        unit(Category.SPEED, NAUTICAL_MILE / HOUR, "kn");
        unit(Category.SPEED, MILE / HOUR, "mph");
        metric(Category.SPEED, 1 / HOUR, "m/h", "m/hr");
        metric(Category.SPEED, 1, "m/s", "m/sec");

        String[] prefixes = {"Y", "Z", "E", "P", "T", "G", "M", "k", "h", "da", "e",
                "d", "c", "m", "u", "n", "p", "f", "a", "z", "y"};
        int[] exponents = {24, 21, 18, 15, 12, 9, 6, 3, 2, 1, 1, -1, -2, -3, -6, -9, -12, -15, -18, -21, -24};
        for (int i = 0; i < prefixes.length; i++) {
            METRIC_PREFIXES.put(prefixes[i], Double.parseDouble("1e" + exponents[i]));
        }
        String binary = "kMGTPEZY";
        for (int i = 0; i < binary.length(); i++) {
            BINARY_PREFIXES.put(binary.charAt(i) + "i", Math.scalb(1.0, 10 * (i + 1)));
        }
    }

    public static final FreeRefFunction CONVERT = numberFunction(3, 3, args -> {
        double number = args.strictNumber(0);
        String fromName = args.text(1);
        String toName = args.text(2);
        Unit from = find(fromName);
        Unit to = find(toName);
        if (from == null || to == null || from.category != to.category) {
            throw new EvaluationException(ErrorEval.NA);
        }
        if (fromName.equals(toName)) {
            return number;
        }
        if (from.category == Category.TEMPERATURE) {
            if (from.offset == to.offset) {
                // without the rounding errors of the offset
                return number * from.factor / to.factor;
            }
            return (number + from.offset) * from.factor / to.factor - to.offset;
        }
        return number * from.factor / to.factor;
    });

    private Convert() {
        // no instances of this class
    }

    private static double cubeInLitres(double metres) {
        return metres * metres * metres * 1000;
    }

    private static void unit(Category category, double factor, String... names) {
        for (String name : names) {
            UNITS.put(name, new Unit(category, factor, 0));
        }
    }

    private static void metric(Category category, double factor, String... names) {
        power(category, factor, 1, names);
    }

    private static void power(Category category, double factor, int power, String... names) {
        unit(category, factor, names);
        for (String name : names) {
            METRIC.put(name, power);
        }
    }

    private static void temperature(double offset, double factor, String... names) {
        for (String name : names) {
            UNITS.put(name, new Unit(Category.TEMPERATURE, factor, offset));
        }
    }

    private static Unit find(String name) {
        Unit unit = UNITS.get(name);
        // a prefix has 1 or 2 characters
        for (int length = 1; unit == null && length <= 2 && length < name.length(); length++) {
            unit = findWithPrefix(name.substring(0, length), name.substring(length));
        }
        return unit;
    }

    private static Unit findWithPrefix(String prefix, String name) {
        Unit unit = UNITS.get(name);
        Integer power = METRIC.get(name);
        if (unit == null || power == null) {
            return null;
        }
        Double multiple = METRIC_PREFIXES.get(prefix);
        if (multiple == null && unit.category == Category.INFORMATION) {
            multiple = BINARY_PREFIXES.get(prefix);
        }
        if (multiple == null) {
            return null;
        }
        double factor = multiple;
        for (int i = 1; i < power; i++) {
            factor *= multiple;
        }
        // the offset is in units without the prefix
        return new Unit(unit.category, unit.factor * factor, unit.offset / factor);
    }
}
