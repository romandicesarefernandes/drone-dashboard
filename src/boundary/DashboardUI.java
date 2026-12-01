package boundary;

import control.AlertController;
import control.CropGrowthController;
import control.EquipmentController;
import control.SoilMoistureController;

import java.util.function.Consumer;

import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import entity.Field;
import java.time.LocalDate;
import java.util.List;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import entity.CropGrowthRecord;
import entity.Equipment;
import entity.Alert;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.Priority;

public class DashboardUI implements Page {

    private final SoilMoistureController soilController;
    private final CropGrowthController growthController;
    private final EquipmentController equipmentController;
    private final AlertController alertController;

    private final Consumer<String> navigate;

    private final BorderPane view = new BorderPane();

    public DashboardUI(
            SoilMoistureController soilController,
            CropGrowthController growthController,
            EquipmentController equipmentController,
            AlertController alertController,
            Consumer<String> navigate) {

        this.soilController = soilController;
        this.growthController = growthController;
        this.equipmentController = equipmentController;
        this.alertController = alertController;
        this.navigate = navigate;

        view.setTop(Page.header(
                "Dashboard Overview",
                "Soil Moisture, Crop Health, Equipment and Alerts"));
    }

    @Override
    public String getNavLabel() {
        return "Dashboard";
    }

    @Override
    public Node getView() {
        return view;
    }

    @Override
    public void onShow() {
        refresh();
    }

    private void refresh() {

        GridPane grid = new GridPane();

        grid.setPadding(new Insets(24));
        grid.setHgap(24);
        grid.setVgap(24);

        // Divide the dashboard into two equally sized columns.
        ColumnConstraints column1 = new ColumnConstraints();
        column1.setPercentWidth(50);
        column1.setHgrow(Priority.ALWAYS);

        ColumnConstraints column2 = new ColumnConstraints();
        column2.setPercentWidth(50);
        column2.setHgrow(Priority.ALWAYS);

        grid.getColumnConstraints().addAll(column1, column2);

        // Divide the dashboard into two equally sized rows.
        RowConstraints row1 = new RowConstraints();
        row1.setPercentHeight(50);
        row1.setVgrow(Priority.ALWAYS);

        RowConstraints row2 = new RowConstraints();
        row2.setPercentHeight(50);
        row2.setVgrow(Priority.ALWAYS);

        grid.getRowConstraints().addAll(row1, row2);

        VBox soilCard = buildSoilCard();
        VBox cropCard = buildCropCard();
        VBox equipmentCard = buildEquipmentCard();
        VBox alertsCard = buildAlertsCard();

        // Allow each card to expand and fill its grid cell.
        for (VBox card : List.of(
                soilCard, cropCard, equipmentCard, alertsCard)) {

            card.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
            card.setPadding(new Insets(24));
            card.setSpacing(12);
        }

        grid.add(soilCard, 0, 0);
        grid.add(cropCard, 1, 0);
        grid.add(equipmentCard, 0, 1);
        grid.add(alertsCard, 1, 1);

        view.setCenter(grid);
    }
    
    private VBox buildSoilCard() {

        double totalMoisture = 0;
        int monitoredFields = 0;
        int fieldsAtRisk = 0;
        int dryZones = 0;

        // Retrieve the latest moisture scan for each field.
        for (Field field : soilController.fields()) {

            List<LocalDate> dates =
                    soilController.scanDates(field.fieldId());

            if (dates.isEmpty()) {
                continue;
            }

            List<SoilMoistureController.Zone> zones =
                    soilController.getMoistureMap(
                            field.fieldId(), dates.get(0));

            if (zones.isEmpty()) {
                continue;
            }

            totalMoisture += SoilMoistureController.average(zones);
            monitoredFields++;

            int belowThreshold = soilController.zonesBelowLow(
                    field.fieldId(), zones).size();

            dryZones += belowThreshold;

            if (belowThreshold > 0) {
                fieldsAtRisk++;
            }
        }

        double average = monitoredFields == 0
                ? 0 : totalMoisture / monitoredFields;

        Label moisture = new Label(monitoredFields == 0
                ? "No scan data"
                : String.format("%.1f%%", average));

        moisture.setStyle("-fx-font-size: 40px; -fx-font-weight: bold;");

        Label description = new Label("Average soil moisture");
        Label fields = new Label("Fields monitored: " + monitoredFields);
        Label risk = new Label("Fields requiring attention: " + fieldsAtRisk);
        Label dry = new Label("Zones below threshold: " + dryZones);

        Button details = new Button("View Soil Moisture");
        details.setOnAction(e -> navigate.accept("Soil Moisture"));

        return Page.card("Soil Moisture",
                moisture, description, fields, risk, dry, details);
    }
    private VBox buildCropCard() {

        double totalNdvi = 0;
        int monitoredFields = 0;
        int fieldsAtRisk = 0;
        int laggingZones = 0;

        // Retrieve the latest crop growth record for each field.
        for (Field field : growthController.fields()) {

            CropGrowthRecord record =
                    growthController.latestRecord(field.fieldId());

            if (record == null) {
                continue;
            }

            totalNdvi += record.ndvi();
            monitoredFields++;

            LocalDate date = record.recordedAt().toLocalDate();

            List<CropGrowthController.ZoneGrowth> zones =
                    growthController.growthByZone(field.fieldId(), date);

            int belowExpected = 0;

            // Identify zones growing below expected levels.
            for (CropGrowthController.ZoneGrowth zone : zones) {

                if ("Below expected".equals(zone.status())) {
                    belowExpected++;
                }
            }

            laggingZones += belowExpected;

            if (belowExpected > 0) {
                fieldsAtRisk++;
            }
        }

        double average = monitoredFields == 0
                ? 0 : totalNdvi / monitoredFields;

        Label ndvi = new Label(monitoredFields == 0
                ? "No scan data"
                : String.format("%.2f", average));

        ndvi.setStyle("-fx-font-size: 40px; -fx-font-weight: bold;");

        Label description = new Label("Average NDVI");
        Label fields = new Label("Fields monitored: " + monitoredFields);
        Label risk = new Label("Fields requiring attention: " + fieldsAtRisk);
        Label lagging = new Label("Zones below expected growth: " + laggingZones);

        Button details = new Button("View Crop Health");
        details.setOnAction(e -> navigate.accept("Crop Health"));

        return Page.card("Crop Health",
                ndvi, description, fields, risk, lagging, details);
    }
    private VBox buildEquipmentCard() {

        List<Equipment> equipment = equipmentController.all();

        int total = equipment.size();
        int active = 0;
        int idle = 0;
        int missing = 0;
        int outsideGeofence = 0;

        // Count equipment based on its current status.
        for (Equipment item : equipment) {

            if (Equipment.ACTIVE.equals(item.getStatus())) {
                active++;
            }
            else if (Equipment.IDLE.equals(item.getStatus())) {
                idle++;
            }
            else if (Equipment.MISSING.equals(item.getStatus())) {
                missing++;
            }

            // Check whether equipment is outside its assigned geofence.
            if (equipmentController.isOutsideGeofence(item)) {
                outsideGeofence++;
            }
        }

        Label totalEquipment = new Label(String.valueOf(total));

        totalEquipment.setStyle("-fx-font-size: 40px; -fx-font-weight: bold;");

        Label description = new Label("Total tracked equipment");
        Label activeLabel = new Label("Active equipment: " + active);
        Label idleLabel = new Label("Idle equipment: " + idle);
        Label missingLabel = new Label("Missing equipment: " + missing);
        Label geofenceLabel = new Label(
                "Outside geofence: " + outsideGeofence);

        Button details = new Button("View Equipment");
        details.setOnAction(e -> navigate.accept("Equipment"));

        return Page.card("Equipment Tracking",
                totalEquipment, description, activeLabel,
                idleLabel, missingLabel, geofenceLabel, details);
    }
    private VBox buildAlertsCard() {

        List<Alert> alerts = alertController.getAlerts();

        int active = 0;
        int critical = 0;
        int high = 0;
        int acknowledged = 0;

        // Count alerts based on status and severity.
        for (Alert alert : alerts) {

            if ("Active".equalsIgnoreCase(alert.status())) {

                active++;

                if ("Critical".equalsIgnoreCase(alert.severity())) {
                    critical++;
                }
                else if ("High".equalsIgnoreCase(alert.severity())) {
                    high++;
                }
            }
            else if ("Acknowledged".equalsIgnoreCase(alert.status())) {
                acknowledged++;
            }
        }

        Label activeAlerts = new Label(String.valueOf(active));

        activeAlerts.setStyle("-fx-font-size: 40px; -fx-font-weight: bold;");

        Label description = new Label("Active alerts");
        Label criticalLabel = new Label("Critical alerts: " + critical);
        Label highLabel = new Label("High severity alerts: " + high);
        Label acknowledgedLabel = new Label(
                "Acknowledged alerts: " + acknowledged);

        Button details = new Button("View Alerts");
        details.setOnAction(e -> navigate.accept("Alerts"));

        return Page.card("Alerts & Notifications",
                activeAlerts, description, criticalLabel,
                highLabel, acknowledgedLabel, details);
    }
}