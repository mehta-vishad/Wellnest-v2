package com.wellnest;

import com.wellnest.messages.WellNestMessage;

import akka.actor.typed.receptionist.ServiceKey;

/**
 * Service keys for actor discovery in the cluster
 */
public class WellNestServiceKey {
    
    public static final ServiceKey<WellNestMessage> ROUTER_KEY = 
        ServiceKey.create(WellNestMessage.class, "router");
    
    public static ServiceKey<WellNestMessage> routerKey() {
        return ROUTER_KEY;
    }
}
