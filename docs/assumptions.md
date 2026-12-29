# Assumptions and limits

1. **Data source:** the Competitor Beta workbook (orders, vehicles, distance matrix) exported to CSV, without changes.
2. **Planning period:** the 1,800 orders are planned as one period of several working days. Vehicles start fresh each day at 08:00 and work at most `Max_Working_Minutes` (480).
3. **Distance source:** routing uses the Zone Distance Matrix. The `Distance_Km` column in the orders differs from the matrix by about 5.7 km on average, so it is only used for validation.
4. **Speed:** 30 km/h, calibrated from the existing plan (total planned distance / total travel time = 30.5 km/h).
5. **Same-zone stops:** 2 km between two stops in the same zone (changeable on the web page).
6. **Round trips:** every trip returns to its hub and the return distance is counted. The baseline distance in the data does not say whether it includes a return, so our saving is a careful figure.
7. **Vehicle rules:** an order needs its required vehicle class or a bigger one, and the weight must fit. Bigger vehicles are used for smaller orders only after same-class orders are served (and only if the setting is on).
8. **Time windows:** the day starts at 08:00. A window is treated as a deadline. "Flexible" means any time before 17:00. A stop is On Time if it is no more than 12 minutes after the window end. This is the same rule that the supplied data follows (On Time means delay of 12 min or less).
9. **Baseline cost:** existing planned distance x cost per km of the vehicle type the order requires.
10. **Baseline working days:** estimated from capacity: total existing time at the busiest hub divided by that hub's available vehicle minutes, rounded up.
11. **Not included:** live traffic, split deliveries, driver breaks, loading time at the hub, vehicle breakdowns.
