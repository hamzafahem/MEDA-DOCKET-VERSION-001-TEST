package com.example.docket_medaf.Repository;

import com.example.docket_medaf.Dto.DataGridRequest;
import com.example.docket_medaf.Dto.DataGridResponse;

public interface DocketQueryRepository {
    DataGridResponse queryDockets(DataGridRequest req);
}
