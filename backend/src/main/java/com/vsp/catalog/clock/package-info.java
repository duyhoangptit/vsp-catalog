/**
 * Central system clock for non-production environments: FIXED / OFFSET override stored in PostgreSQL and broadcast
 * to every VSP service on Redis ({@code vsp:clock:override} key + {@code vsp:clock} topic).
 */
@org.springframework.modulith.ApplicationModule(displayName = "System clock")
package com.vsp.catalog.clock;
