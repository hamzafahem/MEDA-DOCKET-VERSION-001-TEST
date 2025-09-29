package com.example.docket_medaf.Service.importt;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.Comparator;
import java.util.Set;
import java.util.HashSet;

import com.example.docket_medaf.Entity.Docket;
import com.example.docket_medaf.Entity.Status;
import com.example.docket_medaf.Repository.DocketRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocketExcelImportService {
    private final DocketRepository docketRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private static final String RECEIVED_BLOCK = String.join("\n",
            "MEDAFRICA LOGISTICS",
            "195 BD EMILE ZOLA ETG 7 N°21",
            "CASABLANCA MAROC");

    private static final ZoneId MA_TZ = ZoneId.of("Africa/Casablanca");

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("dd MM yyyy HH:mm"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("dd MM yyyy"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd"));

    // Énumération des stratégies d'import
    public enum ImportStrategy {
        SMART_UPDATE, // Complète seulement les données manquantes
        SKIP_EXISTING, // Ignore complètement les dockets existants
        OVERWRITE // Remplace toutes les données existantes
    }

    // Énumération des types de fichiers
    public enum FileType {
        PLANNED, // Fichiers avec "_planned" dans le nom
        REGULAR, // Fichiers normaux avec données complètes
        PARTIAL // Fichiers avec données partielles
    }

    // Méthode principale avec stratégie (nouvelle)
    @Transactional(rollbackFor = Exception.class)
    public ImportResult importDockets(MultipartFile file, String strategyStr) throws Exception {
        ImportStrategy strategy = parseStrategy(strategyStr);
        FileType fileType = detectFileType(file);
        return importDocketsWithStrategy(file, strategy, fileType);
    }

    // Méthode de compatibilité arrière (ancienne signature)
    @Transactional(rollbackFor = Exception.class)
    public ImportResult importDockets(MultipartFile file) throws Exception {
        return importDockets(file, "smart-update");
    }

    // Détecter le type de fichier
    private FileType detectFileType(MultipartFile file) {
        String filename = file.getOriginalFilename();
        if (filename == null)
            return FileType.REGULAR;

        String lowerName = filename.toLowerCase();
        if (lowerName.contains("planned") || lowerName.contains("plan")) {
            log.info("Fichier détecté comme PLANNED: {}", filename);
            return FileType.PLANNED;
        }
        return FileType.REGULAR;
    }

    // Méthode pour analyser la stratégie depuis la string
    private ImportStrategy parseStrategy(String strategyStr) {
        if (strategyStr == null)
            return ImportStrategy.SMART_UPDATE;

        return switch (strategyStr.toLowerCase().replace("-", "_")) {
            case "smart_update", "smart" -> ImportStrategy.SMART_UPDATE;
            case "skip_existing", "skip" -> ImportStrategy.SKIP_EXISTING;
            case "overwrite", "replace" -> ImportStrategy.OVERWRITE;
            default -> ImportStrategy.SMART_UPDATE;
        };
    }

    // Méthode principale d'import avec stratégie et type de fichier
    @Transactional(rollbackFor = Exception.class)
    public ImportResult importDocketsWithStrategy(MultipartFile file, ImportStrategy strategy, FileType fileType)
            throws Exception {
        if (file == null || file.isEmpty())
            throw new IllegalArgumentException("Empty file");

        long startNs = System.nanoTime();
        int created = 0, updated = 0, skipped = 0, processed = 0;
        List<String> errors = new ArrayList<>();
        List<String> details = new ArrayList<>();
        String sheetNameUsed;

        log.info("Import démarré - Fichier: {}, Type: {}, Stratégie: {}",
                file.getOriginalFilename(), fileType, strategy);

        try (InputStream is = file.getInputStream(); Workbook wb = new XSSFWorkbook(is)) {
            Sheet sheet = Optional.ofNullable(wb.getSheet("Dockets")).orElse(wb.getSheetAt(0));
            if (sheet == null)
                throw new IllegalArgumentException("No sheet found");
            sheetNameUsed = sheet.getSheetName();

            Map<String, Integer> col = headerMap(sheet.getRow(0));

            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null)
                    continue;

                try {
                    boolean[] result = processRowWithStrategy(row, col, r, strategy, fileType);
                    if (result[0]) { // created
                        created++;
                        String statusInfo = fileType == FileType.PLANNED ? " (PLANNED)" : "";
                        details.add("Row " + (r + 1) + " -> CREATED" + statusInfo);
                    } else if (result[1]) { // updated
                        updated++;
                        details.add("Row " + (r + 1) + " -> UPDATED (" + strategy.name() + ")");
                    } else { // skipped
                        skipped++;
                        String reason = strategy == ImportStrategy.SKIP_EXISTING ? "EXISTS" : "NO_NEW_DATA";
                        details.add("Row " + (r + 1) + " -> SKIPPED (" + reason + ")");
                    }
                    processed++;
                } catch (Exception ex) {
                    skipped++;
                    String msg = "Row " + (r + 1) + " import error: " + ex.getMessage();
                    log.warn(msg, ex);
                    errors.add(msg);
                    processed++;
                    entityManager.clear();
                }
            }
        }

        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);
        double rowsPerSecond = elapsedMs > 0 ? (processed * 1000.0) / elapsedMs : 0.0;

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("fileName", file.getOriginalFilename());
        metadata.put("fileType", fileType.name());
        metadata.put("strategy", strategy.name());
        metadata.put("timezone", MA_TZ.toString());
        metadata.put("importAt", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")));
        metadata.put("processedRows", processed);
        metadata.put("sheetName", sheetNameUsed);

        log.info("Import terminé - Type: {}, Créés: {}, Mis à jour: {}, Ignorés: {}, Erreurs: {}",
                fileType, created, updated, skipped, errors.size());

        return new ImportResult(created, updated, skipped, errors, elapsedMs, rowsPerSecond, metadata, details);
    }

    // Nouvelle méthode processRowWithStrategy qui gère les différentes stratégies
    // ET types de fichiers
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    private boolean[] processRowWithStrategy(Row row, Map<String, Integer> col, int rowIndex, ImportStrategy strategy,
            FileType fileType) {
        try {
            String docketNo = findDocketNumber(row, col);
            if (docketNo == null || docketNo.isBlank()) {
                return new boolean[] { false, false, true }; // skipped
            }

            Optional<Docket> existingOpt;
            try {
                existingOpt = docketRepository.findByDocketNumberWithStatuses(docketNo);
            } catch (Exception e) {
                log.warn("Error finding docket by number '{}': {}", docketNo, e.getMessage());
                existingOpt = Optional.empty();
            }

            // Appliquer la stratégie
            switch (strategy) {
                case SKIP_EXISTING:
                    if (existingOpt.isPresent()) {
                        return new boolean[] { false, false, true }; // skipped - exists
                    }
                    break;

                case OVERWRITE:
                    // Continue avec l'overwrite logic
                    break;

                case SMART_UPDATE:
                default:
                    // Continue avec la smart update logic
                    break;
            }

            Docket d = existingOpt.orElseGet(() -> {
                Docket newDocket = new Docket();
                newDocket.setDocketNumber(docketNo);
                return newDocket;
            });

            boolean isNew = d.getId() == null;
            boolean wasUpdated = false;

            // Appliquer la logique selon la stratégie ET le type de fichier
            if (strategy == ImportStrategy.OVERWRITE && !isNew) {
                wasUpdated = applyOverwriteLogic(d, row, col, fileType);
            } else {
                wasUpdated = applySmartUpdateLogic(d, row, col, isNew, fileType);
            }

            // Sauvegarder et retourner le résultat
            if (isNew) {
                try {
                    docketRepository.save(d);
                    entityManager.flush();
                    return new boolean[] { true, false, false }; // created
                } catch (Exception e) {
                    log.error("Failed to save new docket '{}': {}", docketNo, e.getMessage());
                    throw new RuntimeException("Failed to save docket: " + e.getMessage(), e);
                }
            } else if (wasUpdated) {
                try {
                    docketRepository.save(d);
                    entityManager.flush();
                    return new boolean[] { false, true, false }; // updated
                } catch (Exception e) {
                    log.error("Failed to update docket '{}': {}", docketNo, e.getMessage());
                    throw new RuntimeException("Failed to update docket: " + e.getMessage(), e);
                }
            } else {
                return new boolean[] { false, false, true }; // skipped - no changes needed
            }

        } catch (Exception e) {
            log.error("Error processing row {}: {}", rowIndex + 1, e.getMessage(), e);
            throw e;
        }
    }

    // Logique Smart Update adaptée au type de fichier
    private boolean applySmartUpdateLogic(Docket d, Row row, Map<String, Integer> col, boolean isNew,
            FileType fileType) {
        boolean wasUpdated = false;

        // === GESTION SPÉCIALE POUR LES FICHIERS PLANNED ===
        if (fileType == FileType.PLANNED) {
            if (isNew) {
                d.setCreatedAt(LocalDateTime.now());
                d.setReceiver(RECEIVED_BLOCK);
                wasUpdated = true;
                log.debug("Nouveau docket planned créé: {}", d.getDocketNumber());
            }

            // Pour les fichiers planned, statut calculé séparément
            boolean statusUpdated = handleDatesAndStatuses(d, row, col, false, fileType);
            if (statusUpdated)
                wasUpdated = true;

            return applyBasicFieldsUpdate(d, row, col) || wasUpdated;
        }

        // === LOGIQUE NORMALE POUR LES FICHIERS RÉGULIERS ===

        // Mettre à jour les champs de base (sender, flight, carrier, etc.)
        wasUpdated |= updateBasicFields(d, row, col);

        // CALCUL INTELLIGENT DU STATUT selon les dates
        boolean statusUpdated = handleDatesAndStatuses(d, row, col, false, fileType);
        if (statusUpdated)
            wasUpdated = true;

        // CreatedAt - utiliser la date du fichier ou maintenant
        LocalDateTime createdDate = findDateValue(row, col, "Date", "date", "created", "création");
        if (createdDate != null && d.getCreatedAt() == null) {
            d.setCreatedAt(createdDate);
            wasUpdated = true;
        } else if (isNew && d.getCreatedAt() == null) {
            d.setCreatedAt(LocalDateTime.now());
            wasUpdated = true;
        }

        // Receiver - seulement si vide
        if (d.getReceiver() == null || d.getReceiver().isBlank()) {
            d.setReceiver(RECEIVED_BLOCK);
            wasUpdated = true;
        }

        return wasUpdated || isNew;
    }

    // Helper pour mettre à jour les champs de base
    private boolean updateBasicFields(Docket d, Row row, Map<String, Integer> col) {
        boolean wasUpdated = false;

        // Sender
        String newSender = truncateString(findFieldValue(row, col, "Sender", "sender", "expéditeur", "shipper"), 255);
        if (newSender != null && !newSender.isBlank() && (d.getSender() == null || d.getSender().isBlank())) {
            d.setSender(newSender);
            wasUpdated = true;
        }

        // Flight
        String newFlight = truncateString(findFieldValue(row, col, "Flight", "flight", "vol", "flight number"), 100);
        if (newFlight != null && !newFlight.isBlank() && (d.getFlight() == null || d.getFlight().isBlank())) {
            d.setFlight(newFlight);
            wasUpdated = true;
        }

        // Carrier
        String newCarrier = truncateString(findFieldValue(row, col, "Carrier", "carrier", "transporteur", "airline"),
                100);
        if (newCarrier != null && !newCarrier.isBlank() && (d.getCarrier() == null || d.getCarrier().isBlank())) {
            d.setCarrier(newCarrier);
            wasUpdated = true;
        }

        // Package Count
        Integer newPackageCount = findIntegerValue(row, col, "N of Package", "package", "colis", "packages",
                "number of packages");
        if (newPackageCount != null && newPackageCount > 0
                && (d.getPackageCount() == null || d.getPackageCount() == 0)) {
            d.setPackageCount(newPackageCount);
            wasUpdated = true;
        }

        // Weight
        Double newWeight = findDoubleValue(row, col, "Weight", "weight", "poids", "weight (kg)");
        if (newWeight != null && newWeight > 0 && (d.getWeight() == null || d.getWeight() == 0.0)) {
            d.setWeight(newWeight);
            wasUpdated = true;
        }

        return wasUpdated;
    }

    // Mise à jour des champs de base pour les fichiers planned
    private boolean applyBasicFieldsUpdate(Docket d, Row row, Map<String, Integer> col) {
        boolean wasUpdated = false;

        // Mettre à jour seulement les champs disponibles et non vides
        String newSender = truncateString(findFieldValue(row, col, "Sender", "sender", "expéditeur", "shipper"), 255);
        if (newSender != null && !newSender.isBlank() && (d.getSender() == null || d.getSender().isBlank())) {
            d.setSender(newSender);
            wasUpdated = true;
        }

        String newFlight = truncateString(findFieldValue(row, col, "Flight", "flight", "vol", "flight number"), 100);
        if (newFlight != null && !newFlight.isBlank() && (d.getFlight() == null || d.getFlight().isBlank())) {
            d.setFlight(newFlight);
            wasUpdated = true;
        }

        String newCarrier = truncateString(findFieldValue(row, col, "Carrier", "carrier", "transporteur", "airline"),
                100);
        if (newCarrier != null && !newCarrier.isBlank() && (d.getCarrier() == null || d.getCarrier().isBlank())) {
            d.setCarrier(newCarrier);
            wasUpdated = true;
        }

        Integer newPackageCount = findIntegerValue(row, col, "N of Package", "package", "colis", "packages",
                "number of packages");
        if (newPackageCount != null && newPackageCount > 0
                && (d.getPackageCount() == null || d.getPackageCount() == 0)) {
            d.setPackageCount(newPackageCount);
            wasUpdated = true;
        }

        Double newWeight = findDoubleValue(row, col, "Weight", "weight", "poids", "weight (kg)");
        if (newWeight != null && newWeight > 0 && (d.getWeight() == null || d.getWeight() == 0.0)) {
            d.setWeight(newWeight);
            wasUpdated = true;
        }

        return wasUpdated;
    }

    // Logique Overwrite adaptée au type de fichier
    private boolean applyOverwriteLogic(Docket d, Row row, Map<String, Integer> col, FileType fileType) {
        boolean wasUpdated = false;

        // === GESTION SPÉCIALE POUR LES FICHIERS PLANNED ===
        if (fileType == FileType.PLANNED) {
            // Pour les fichiers planned en mode overwrite, réinitialiser au statut
            // "Planned"
            if (!"Planned".equals(d.getStatus())) {
                d.setStatus("Planned");
                d.getStatusHistory().clear();
                addStatusIf(d, "Planned", LocalDateTime.now());
                wasUpdated = true;
            }

            return applyBasicFieldsUpdate(d, row, col) || wasUpdated;
        }

        // === LOGIQUE NORMALE POUR LES FICHIERS RÉGULIERS ===

        // Remplacer tous les champs de base
        String newSender = truncateString(findFieldValue(row, col, "Sender", "sender", "expéditeur", "shipper"), 255);
        if (newSender != null && !newSender.equals(d.getSender())) {
            d.setSender(newSender);
            wasUpdated = true;
        }

        String newFlight = truncateString(findFieldValue(row, col, "Flight", "flight", "vol", "flight number"), 100);
        if (newFlight != null && !newFlight.equals(d.getFlight())) {
            d.setFlight(newFlight);
            wasUpdated = true;
        }

        String newCarrier = truncateString(findFieldValue(row, col, "Carrier", "carrier", "transporteur", "airline"),
                100);
        if (newCarrier != null && !newCarrier.equals(d.getCarrier())) {
            d.setCarrier(newCarrier);
            wasUpdated = true;
        }

        Integer newPackageCount = findIntegerValue(row, col, "N of Package", "package", "colis", "packages",
                "number of packages");
        if (newPackageCount != null && !newPackageCount.equals(d.getPackageCount())) {
            d.setPackageCount(newPackageCount);
            wasUpdated = true;
        }

        Double newWeight = findDoubleValue(row, col, "Weight", "weight", "poids", "weight (kg)");
        if (newWeight != null && !newWeight.equals(d.getWeight())) {
            d.setWeight(newWeight);
            wasUpdated = true;
        }

        // Remplacer les dates et statuts
        boolean statusUpdated = handleDatesAndStatuses(d, row, col, true, fileType);
        if (statusUpdated)
            wasUpdated = true;

        // Remplacer createdAt si une nouvelle date est trouvée
        LocalDateTime createdDate = findDateValue(row, col, "Date", "date", "created", "création");
        if (createdDate != null && !createdDate.equals(d.getCreatedAt())) {
            d.setCreatedAt(createdDate);
            wasUpdated = true;
        }

        return wasUpdated;
    }

    // Gestion intelligente des dates et statuts avec calcul automatique
    private boolean handleDatesAndStatuses(Docket d, Row row, Map<String, Integer> col, boolean overwrite,
            FileType fileType) {
        // Pour les fichiers planned, traitement spécial
        if (fileType == FileType.PLANNED) {
            return handlePlannedFileStatus(d);
        }

        // Récupérer toutes les dates disponibles
        LocalDateTime createdDate = findDateValue(row, col, "Date", "date", "created", "création");
        LocalDateTime arrivedDate = findDateValue(row, col, "Date Arrived", "arrived", "arrivé", "arrival");
        LocalDateTime transferredDate = findDateValue(row, col, "Date Transfered", "transferred", "transfer",
                "transféré");
        LocalDateTime clearedDate = findDateValue(row, col, "Cleared", "cleared", "dédouané", "douane");
        LocalDateTime deliveredDate = findDateValue(row, col, "Delivered", "delivered", "livré", "livraison");

        // Colonnes Casablanca (priorité sur les colonnes standards si disponibles)
        LocalDateTime casaShippedDate = findDateValue(row, col, "Shipped (Casa)", "shipped casa");
        LocalDateTime casaArrivedDate = findDateValue(row, col, "Arrived to final destination (Casa)", "arrived casa");
        LocalDateTime casaTransferDate = findDateValue(row, col, "Transfer To WH (Casa)", "transfer casa");
        LocalDateTime casaClearedDate = findDateValue(row, col, "Cleared (Casa)", "cleared casa");
        LocalDateTime casaDeliveredDate = findDateValue(row, col, "Delivered (Casa)", "delivered casa");

        // Utiliser les dates Casa si disponibles, sinon les dates standards
        LocalDateTime finalShippedDate = casaShippedDate != null ? casaShippedDate : createdDate;
        LocalDateTime finalArrivedDate = casaArrivedDate != null ? casaArrivedDate : arrivedDate;
        LocalDateTime finalTransferDate = casaTransferDate != null ? casaTransferDate : transferredDate;
        LocalDateTime finalClearedDate = casaClearedDate != null ? casaClearedDate : clearedDate;
        LocalDateTime finalDeliveredDate = casaDeliveredDate != null ? casaDeliveredDate : deliveredDate;

        // Initialize status history if needed
        if (d.getStatusHistory() == null) {
            d.setStatusHistory(new ArrayList<>());
        }

        boolean statusUpdated = false;

        if (overwrite) {
            // Mode overwrite - reconstruire tout l'historique
            d.getStatusHistory().clear();
            statusUpdated = true;
        }

        // LOGIQUE INTELLIGENTE : Calculer le statut selon les dates disponibles
        String calculatedStatus = calculateStatusFromDates(
                finalShippedDate, finalArrivedDate, finalTransferDate,
                finalClearedDate, finalDeliveredDate);

        // Construire l'historique des statuts selon la progression
        statusUpdated |= buildStatusHistory(d, calculatedStatus,
                finalShippedDate, finalArrivedDate, finalTransferDate,
                finalClearedDate, finalDeliveredDate, overwrite);

        // Mettre à jour le statut principal
        d.setStatus(calculatedStatus);

        return statusUpdated;
    }

    // Nouvelle méthode pour gérer les fichiers planned
    private boolean handlePlannedFileStatus(Docket d) {
        // Pour les fichiers planned, statut fixe "Planned"
        if (d.getStatusHistory() == null) {
            d.setStatusHistory(new ArrayList<>());
        }

        boolean needsPlannedStatus = d.getStatusHistory().stream()
                .noneMatch(s -> "Planned".equals(s.getStatusName()));

        if (needsPlannedStatus) {
            addStatusIf(d, "Planned", LocalDateTime.now());
            d.setStatus("Planned");
            return true;
        }

        return false;
    }

    // Calculer le statut le plus avancé selon les dates disponibles
    private String calculateStatusFromDates(LocalDateTime shipped, LocalDateTime arrived,
            LocalDateTime transferred, LocalDateTime cleared,
            LocalDateTime delivered) {

        // Logique de progression : du plus récent au plus ancien
        if (delivered != null) {
            return "Delivered";
        }
        if (cleared != null) {
            return "Cleared";
        }
        if (transferred != null) {
            return "In Transit to Destination";
        }
        if (arrived != null) {
            return "Arrived Hub";
        }
        if (shipped != null) {
            return "Shipped";
        }

        // Aucune date trouvée - statut par défaut
        return "Shipped";
    }

    // Construire l'historique des statuts selon la progression
    private boolean buildStatusHistory(Docket d, String finalStatus,
            LocalDateTime shipped, LocalDateTime arrived,
            LocalDateTime transferred, LocalDateTime cleared,
            LocalDateTime delivered, boolean overwrite) {

        boolean statusUpdated = false;
        Set<String> existingStatusNames = new HashSet<>();

        if (!overwrite) {
            existingStatusNames = d.getStatusHistory().stream()
                    .map(Status::getStatusName)
                    .collect(Collectors.toSet());
        }

        // Ajouter les statuts dans l'ordre chronologique selon les dates disponibles
        if (shipped != null) {
            statusUpdated |= addStatusIfNewOrOverwrite(d, existingStatusNames, "Shipped", shipped, overwrite);
        }

        if (arrived != null) {
            statusUpdated |= addStatusIfNewOrOverwrite(d, existingStatusNames, "Arrived Hub", arrived, overwrite);
        }

        if (transferred != null) {
            statusUpdated |= addStatusIfNewOrOverwrite(d, existingStatusNames, "In Transit to Destination", transferred,
                    overwrite);
        }

        if (cleared != null) {
            statusUpdated |= addStatusIfNewOrOverwrite(d, existingStatusNames, "Cleared", cleared, overwrite);
        }

        if (delivered != null) {
            statusUpdated |= addStatusIfNewOrOverwrite(d, existingStatusNames, "Delivered", delivered, overwrite);
        }

        return statusUpdated;
    }

    // Helper pour ajouter un statut selon la stratégie
    private boolean addStatusIfNewOrOverwrite(Docket d, Set<String> existingStatusNames,
            String statusName, LocalDateTime when, boolean overwrite) {
        if (when == null) {
            return false;
        }

        if (overwrite || !existingStatusNames.contains(statusName)) {
            addStatusIf(d, statusName, when);
            return true;
        }

        return false;
    }

    // Ajoute un statut seulement s'il n'existe pas déjà
    private static boolean addStatusIfNew(Docket d, Set<String> existingStatusNames, String statusName,
            LocalDateTime when) {
        if (when == null || existingStatusNames.contains(statusName)) {
            return false;
        }

        addStatusIf(d, statusName, when);
        return true;
    }

    // Met à jour le statut principal avec le plus récent
    private static void updateMainStatus(Docket d) {
        if (d.getStatusHistory() == null || d.getStatusHistory().isEmpty()) {
            return;
        }

        Status latestStatus = d.getStatusHistory().stream()
                .filter(s -> s.getDate() != null)
                .max(Comparator.comparing(Status::getDate))
                .orElse(null);

        if (latestStatus != null) {
            d.setStatus(latestStatus.getStatusName());
        }
    }

    // Méthodes helper pour trouver les valeurs
    private static String findFieldValue(Row row, Map<String, Integer> col, String... possibleNames) {
        for (String name : possibleNames) {
            String value = getString(row, col.get(name));
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private static Integer findIntegerValue(Row row, Map<String, Integer> col, String... possibleNames) {
        for (String name : possibleNames) {
            Integer value = getIntFromCell(row, col.get(name));
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static Double findDoubleValue(Row row, Map<String, Integer> col, String... possibleNames) {
        for (String name : possibleNames) {
            Double value = getDoubleFromCell(row, col.get(name));
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static LocalDateTime findDateValue(Row row, Map<String, Integer> col, String... possibleNames) {
        for (String name : possibleNames) {
            LocalDateTime value = parseDateTime(row, col.get(name));
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static String findDocketNumber(Row row, Map<String, Integer> col) {
        String[] possibleNames = { "Docket N", "Docket", "docket", "Docket Number", "Numero Docket", "ID" };
        return findFieldValue(row, col, possibleNames);
    }

    // Méthodes utilitaires
    private static Map<String, Integer> headerMap(Row header) {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < header.getLastCellNum(); i++) {
            Cell c = header.getCell(i);
            if (c == null)
                continue;
            String name = c.getStringCellValue().trim();
            map.put(name, i);

            // Ajouter des alias pour les noms de colonnes courants
            String normalizedName = name.toLowerCase().replaceAll("\\s+", " ");
            if (normalizedName.contains("docket")) {
                map.put("Docket N", i);
            }
            if (normalizedName.contains("sender") || normalizedName.contains("expéditeur")) {
                map.put("Sender", i);
            }
            if (normalizedName.contains("flight") || normalizedName.contains("vol")) {
                map.put("Flight", i);
            }
            if (normalizedName.contains("carrier") || normalizedName.contains("transporteur")) {
                map.put("Carrier", i);
            }
            if (normalizedName.contains("weight") || normalizedName.contains("poids")) {
                map.put("Weight", i);
            }
            if (normalizedName.contains("package") || normalizedName.contains("colis")) {
                map.put("N of Package", i);
            }
        }
        return map;
    }

    private static String getString(Row row, Integer idx) {
        if (idx == null)
            return null;
        Cell cell = row.getCell(idx, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (cell == null)
            return null;
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                    ? cell.getLocalDateTimeCellValue().toString()
                    : String.valueOf((long) cell.getNumericCellValue());
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> null;
        };
    }

    private static Integer getIntFromCell(Row row, Integer idx) {
        if (idx == null)
            return null;
        Cell c = row.getCell(idx, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (c == null)
            return null;
        try {
            if (c.getCellType() == CellType.NUMERIC && !DateUtil.isCellDateFormatted(c)) {
                return (int) Math.round(c.getNumericCellValue());
            }
            return parseIntSafe(c.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private static Double getDoubleFromCell(Row row, Integer idx) {
        if (idx == null)
            return null;
        Cell c = row.getCell(idx, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (c == null)
            return null;

        try {
            if (c.getCellType() == CellType.NUMERIC && !DateUtil.isCellDateFormatted(c)) {
                return c.getNumericCellValue();
            }
            return parseDoubleSafe(c.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private static Integer parseIntSafe(String s) {
        try {
            return (s == null || s.isBlank()) ? null : Integer.parseInt(s.replaceAll("[^0-9-]", ""));
        } catch (Exception e) {
            return null;
        }
    }

    private static Double parseDoubleSafe(String s) {
        try {
            return (s == null || s.isBlank()) ? null
                    : Double.parseDouble(s.replace(',', '.').replaceAll("[^0-9.-]", ""));
        } catch (Exception e) {
            return null;
        }
    }

    private static LocalDateTime parseDateTime(Row row, Integer idx) {
        if (idx == null)
            return null;
        Cell cell = row.getCell(idx, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (cell == null)
            return null;

        try {
            if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                return cell.getDateCellValue().toInstant().atZone(MA_TZ).toLocalDateTime();
            }
            String txt = cell.getStringCellValue().trim();
            if (txt.isBlank())
                return null;

            for (DateTimeFormatter f : DATE_FORMATS) {
                try {
                    return LocalDateTime.parse(txt, f);
                } catch (Exception ignore) {
                }
            }
        } catch (Exception ignore) {
        }
        return null;
    }

    private static void addStatusIf(Docket d, String statusName, LocalDateTime when) {
        if (when == null)
            return;
        Status st = new Status();
        st.setStatusName(statusName);
        st.setDate(when);
        st.setDocket(d);
        d.getStatusHistory().add(st);
        d.setStatus(statusName);
    }

    // Utility method for safely truncating strings to fit database constraints
    private static String truncateString(String value, int maxLength) {
        if (value == null)
            return null;
        if (value.length() <= maxLength)
            return value;

        // Truncate and add indicator that it was truncated
        String truncated = value.substring(0, maxLength - 3) + "...";
        log.debug("Truncated field from {} to {} characters", value.length(), truncated.length());
        return truncated;
    }

    // Record pour les résultats d'import
    public record ImportResult(
            int created,
            int updated,
            int skipped,
            List<String> errors,
            long processingTimeMs,
            double rowsPerSecond,
            Map<String, Object> metadata,
            List<String> details) {
    }
}