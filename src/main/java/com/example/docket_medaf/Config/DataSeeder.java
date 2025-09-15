package com.example.docket_medaf.Config;

import com.example.docket_medaf.Entity.*;
import com.example.docket_medaf.Repository.DocketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Random;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final DocketRepository docketRepository;
    private final Random random = new Random();

    // ✅ لائحة الستاتيوس بالأسامي لي كيبغيهم الواجهة و /stats
    private static final List<String> ALLOWED_STATUSES = Arrays.asList(
            "Shipped",
            "Arrived to final destination",
            "Transfer To WH",
            "Cleared",
            "Delivered");

    @Override
    @Transactional
    public void run(String... args) {
        if (docketRepository.count() > 0)
            return;

        String[] senders = { "ABC Corp", "XYZ Ltd", "Morocco Trade", "Atlas Logistics", "Casablanca Shipping" };
        String[] receivers = { "DEF Inc", "Global Imports", "Rabat Warehouse", "Tanger Distribution", "Fes Trading" };
        String[] locations = { "Casablanca", "Rabat", "Tanger", "Fes", "Marrakech", "Agadir", "Oujda", "Meknes" };
        String[] carriers = { "Royal Air Maroc", "DHL", "FedEx", "UPS", "Aramex" };
        String[] flights = { "AT101", "AT102", "AT201", "DH301", "FX401", null };
        String[] documentTypes = { "INVOICE", "POD", "LTA", "CUSTOMS", "RECEIPT" };
        String[] actions = { "CREATED", "UPDATED", "STATUS_CHANGED", "DOCUMENT_ADDED", "DELIVERED" };

        for (int i = 1; i <= 100; i++) {
            Docket docket = new Docket();
            docket.setDocketNumber("DCK" + String.format("%06d", i));
            docket.setSender(senders[random.nextInt(senders.length)]);
            docket.setReceiver(receivers[random.nextInt(receivers.length)]);
            docket.setFromLocation(locations[random.nextInt(locations.length)]);
            docket.setToLocation(locations[random.nextInt(locations.length)]);
            docket.setFlight(flights[random.nextInt(flights.length)]);
            docket.setCarrier(random.nextBoolean() ? carriers[random.nextInt(carriers.length)] : null);
            docket.setPackageCount(random.nextInt(10) + 1);
            docket.setWeight(Math.round((random.nextDouble() * 50 + 0.5) * 100.0) / 100.0);

            // ✅ اختار status من اللائحة المسموح بها
            int finalIdx = random.nextInt(ALLOWED_STATUSES.size()); // 0..4
            String finalStatus = ALLOWED_STATUSES.get(finalIdx);
            docket.setStatus(finalStatus);

            LocalDateTime baseTime = LocalDateTime.now().minusDays(random.nextInt(30));
            docket.setCreatedAt(baseTime);
            docket.setUpdatedAt(baseTime.plusHours(random.nextInt(72)));

            // ✅ statusHistory بالتوالي حتى يوصل للـ finalStatus
            List<Status> statusHistory = new ArrayList<>();
            for (int j = 0; j <= finalIdx; j++) {
                Status s = new Status();
                s.setStatusName(ALLOWED_STATUSES.get(j)); // نفس الأسامي ديال الواجهة
                s.setDate(baseTime.plusHours(j * 6L));
                s.setDocket(docket);
                statusHistory.add(s);
            }
            docket.setStatusHistory(statusHistory);

            // Documents
            List<Document> documents = new ArrayList<>();
            int docCount = random.nextInt(3) + 1;
            for (int j = 0; j < docCount; j++) {
                Document doc = new Document();
                doc.setType(documentTypes[random.nextInt(documentTypes.length)]);
                doc.setFileName("doc_" + i + "_" + j + ".pdf");
                doc.setFilePath("/uploads/" + doc.getFileName());
                doc.setUploadedAt(baseTime.plusHours(random.nextInt(24)));
                doc.setDocket(docket);
                documents.add(doc);
            }
            docket.setDocuments(documents);

            // Historiques
            List<Historique> historiques = new ArrayList<>();
            int historyCount = random.nextInt(4) + 1;
            for (int j = 0; j < historyCount; j++) {
                Historique h = new Historique();
                h.setAction(actions[random.nextInt(actions.length)]);
                h.setDate(baseTime.plusHours(j * 3L));
                h.setDocket(docket);
                historiques.add(h);
            }
            docket.setHistoriques(historiques);

            docketRepository.save(docket);
        }
        System.out.println("Seeding completed! Created 100 test dockets with required statuses and related data.");
    }
}
