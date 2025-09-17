package com.aforo.metering.util;

import com.aforo.metering.remote.dto.UsageConditionDTO;
import com.jayway.jsonpath.JsonPath;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * Helper that evaluates a list of UsageConditionDTOs against a JSON payload.
 * <p>
 * For now supports basic operators: EQUALS, NOT_EQUALS, STARTS_WITH, ENDS_WITH,
 * CONTAINS, GT, LT, GTE, LTE.  Extend as needed.
 */
@Slf4j
public class ConditionEvaluator {

    public static boolean matches(String jsonPayload, List<UsageConditionDTO> conditions) {
        if (conditions == null || conditions.isEmpty()) return true; // none → auto pass

        for (UsageConditionDTO c : conditions) {
            try {
                Object valueObj = JsonPath.read(jsonPayload, "$." + c.getDimension());
                String actual = valueObj == null ? null : valueObj.toString();
                if (!test(actual, c.getOperator(), c.getValue())) {
                    return false; // one failure breaks
                }
            } catch (Exception ex) {
                log.debug("JsonPath not found or parse error for dimension {}: {}", c.getDimension(), ex.getMessage());
                return false;
            }
        }
        return true;
    }

    private static boolean test(String actual, String op, String expected) {
        if (actual == null) return false;
        op = op == null ? "" : op.toUpperCase();
        switch (op) {
            case "EQUALS":
            case "=":
                return actual.equals(expected);
            case "NOT_EQUALS":
            case "!=":
                return !actual.equals(expected);
            case "STARTS_WITH":
                return actual.startsWith(expected);
            case "ENDS_WITH":
                return actual.endsWith(expected);
            case "CONTAINS":
                return actual.contains(expected);
            case ">":
            case "GT":
                return parseDouble(actual) > parseDouble(expected);
            case "<":
            case "LT":
                return parseDouble(actual) < parseDouble(expected);
            case ">=":
            case "GTE":
                return parseDouble(actual) >= parseDouble(expected);
            case "<=":
            case "LTE":
                return parseDouble(actual) <= parseDouble(expected);
            default:
                log.warn("Unsupported operator {}", op);
                return false;
        }
    }

    private static double parseDouble(String s) {
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException ex) {
            return Double.NaN;
        }
    }
}
