package com.logismart;

import com.logismart.service.DataException;
import com.logismart.service.DeliveryService;
import com.logismart.service.PlannerConfig;
import com.logismart.web.WebServer;

/**
 * Entry point.
 *   java -jar smart-delivery.jar          starts the web application (PORT env var, default 8080)
 *   java -jar smart-delivery.jar --cli    prints the KPI comparison in the console
 */
public final class Main {

    public static void main(String[] args) throws Exception {
        try {
            DeliveryService svc = new DeliveryService(DeliveryService.defaultDataDir());
            if (args.length > 0 && "--cli".equals(args[0])) {
                CliRunner.run(svc, new PlannerConfig());
                return;
            }
            String portText = System.getenv("PORT");
            int port = portText == null || portText.isEmpty() ? 8080 : Integer.parseInt(portText);
            new WebServer(svc, port).start();
        } catch (DataException e) {
            System.err.println("Could not start: " + e.getMessage());
            System.exit(1);
        }
    }
}
