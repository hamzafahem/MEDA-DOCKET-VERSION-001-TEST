package com.example.docket_medaf.Mapper;

import org.springframework.stereotype.Component;
import com.example.docket_medaf.Dto.DocketCreateRequest;
import com.example.docket_medaf.Dto.DocketDto;
import com.example.docket_medaf.Dto.DocketUpdateRequest;
import com.example.docket_medaf.Entity.Docket;

@Component
public class DocketMapper {

    public DocketDto toDto(Docket e) {
        if (e == null)
            return null;
        DocketDto d = new DocketDto();
        d.setId(e.getId());
        d.setDocketNumber(e.getDocketNumber());
        d.setSender(e.getSender());
        d.setReceiver(e.getReceiver());
        d.setFromLocation(e.getFromLocation());
        d.setToLocation(e.getToLocation());
        d.setWeight(e.getWeight());
        d.setPackageCount(e.getPackageCount());
        d.setStatus(e.getStatus());
        d.setCreatedAt(e.getCreatedAt());
        d.setUpdatedAt(e.getUpdatedAt());
        return d;
    }

    public Docket fromCreate(DocketCreateRequest r) {
        Docket e = new Docket();
        e.setDocketNumber(r.getDocketNumber());
        e.setSender(r.getSender());
        e.setReceiver(r.getReceiver());
        e.setFromLocation(r.getFromLocation());
        e.setToLocation(r.getToLocation());

        // ⬇️ تفادي NPE (auto-unboxing) إلى جا null
        e.setWeight(r.getWeight() == null ? 0.0 : r.getWeight());
        e.setPackageCount(r.getPackageCount() == null ? 0 : r.getPackageCount());

        e.setStatus(r.getStatus());
        e.setFlight(r.getFlight());
        e.setCarrier(r.getCarrier());
        return e;
    }

    public void updateEntity(Docket e, DocketUpdateRequest r) {
        e.setDocketNumber(r.getDocketNumber());
        e.setSender(r.getSender());
        e.setReceiver(r.getReceiver());
        e.setFromLocation(r.getFromLocation());
        e.setToLocation(r.getToLocation());

        // ⬇️ خليه يحتافظ بالقيم القديمة إلا جا null
        if (r.getWeight() != null)
            e.setWeight(r.getWeight());
        if (r.getPackageCount() != null)
            e.setPackageCount(r.getPackageCount());

        e.setStatus(r.getStatus());
        e.setFlight(r.getFlight());
        e.setCarrier(r.getCarrier());
        // updatedAt كيتمرّق أتوماتيكياً بـ @UpdateTimestamp
    }
}
