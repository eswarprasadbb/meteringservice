package com.aforo.metering.core;

import com.aforo.metering.core.model.RuleResult;
import com.aforo.metering.core.model.TransactionContext;

/**
 * Strategy interface – one implementation per pricing model.
 * Spring will autodetect beans that implement it.
 */
public interface PricingRule {

    /** The engine feeds a fully-populated context here. */
    RuleResult execute(TransactionContext ctx);
}
