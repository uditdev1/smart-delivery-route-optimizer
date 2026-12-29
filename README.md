# Smart Delivery Route and Resource Optimization System

Minor project (MSDS-MINOR-OPT-001) for LogiSmart India. Java 17+, Maven, no web framework.

## Run
    mvn package            # builds target/smart-delivery.jar and runs 26 tests
    java -jar target/smart-delivery.jar          # web app on http://localhost:8080
    java -jar target/smart-delivery.jar --cli    # prints the KPI table in the console

Environment variables: `PORT` (default 8080), `DATA_DIR` (default `data`).

## Method in one paragraph
Orders wait in a PriorityQueue per hub (High priority first, then earliest delivery window).
Every day each vehicle builds trips: the most urgent order is the seed, then the nearest next stop is added
(nearest-neighbour) while the load fits, the stop will not be late, and the vehicle can still return to its hub
within its working minutes. Orders that cannot be served are listed with a reason.

## Folders
- `src/main/java/com/logismart/model` data classes
- `src/main/java/com/logismart/service` loading, validation, planner, KPIs
- `src/main/java/com/logismart/web` HTTP server and JSON
- `src/main/resources/web` the web page
- `src/test/java` unit and integration tests
- `data` the three CSV files exported from the supplied Excel dataset
- `docs` cloud design, assumptions, screenshots
