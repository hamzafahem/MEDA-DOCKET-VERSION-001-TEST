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
import java.util.List;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner { // <-- مهم

    private final DocketRepository docketRepository; // <-- استعمل الـ interface
    private final Random random = new Random();

    @Override
    @Transactional
    public void run(String... args) { // <-- التوقيع صحيح
        if (docketRepository.count() > 0)
            return;

        String[] senders = { "ABC Corp", "XYZ Ltd", "Morocco Trade", "Atlas Logistics", "Casablanca Shipping" };
        String[] receivers = { "DEF Inc", "Global Imports", "Rabat Warehouse", "Tanger Distribution", "Fes Trading" };
        String[] locations = { "Casablanca", "Rabat", "Tanger", "Fes", "Marrakech", "Agadir", "Oujda", "Meknes" };
        String[] carriers = { "Royal Air Maroc", "DHL", "FedEx", "UPS", "Aramex" };
        String[] flights = { "AT101", "AT102", "AT201", "DH301", "FX401", null };
        String[] statuses = { "SHIPPED", "IN_TRANSIT", "DELIVERED", "PENDING", "CANCELLED" };
        String[] statusNames = { "CREATED", "PICKED_UP", "IN_TRANSIT", "ARRIVED", "DELIVERED", "DELAYED" };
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
            docket.setStatus(statuses[random.nextInt(statuses.length)]);

            LocalDateTime baseTime = LocalDateTime.now().minusDays(random.nextInt(30));
            docket.setCreatedAt(baseTime);
            docket.setUpdatedAt(random.nextBoolean() ? baseTime.plusHours(random.nextInt(48)) : null);

            // statusHistory
            List<Status> statusHistory = new ArrayList<>();
            int statusCount = random.nextInt(3) + 1;
            for (int j = 0; j < statusCount; j++) {
                Status s = new Status();
                s.setStatusName(statusNames[random.nextInt(statusNames.length)]);
                s.setDate(baseTime.plusHours(j * 6));
                s.setDocket(docket);
                statusHistory.add(s);
            }
            docket.setStatusHistory(statusHistory);

            // documents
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

            // historiques
            List<Historique> historiques = new ArrayList<>();
            int historyCount = random.nextInt(4) + 1;
            for (int j = 0; j < historyCount; j++) {
                Historique h = new Historique();
                h.setAction(actions[random.nextInt(actions.length)]);
                h.setDate(baseTime.plusHours(j * 3));
                h.setDocket(docket);
                historiques.add(h);
            }
            docket.setHistoriques(historiques);

            docketRepository.save(docket);
        }
        System.out.println("Seeding completed! Created 100 test dockets with related data.");
    }
}
