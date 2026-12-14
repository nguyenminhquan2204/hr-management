package com.hrmanagement.feature.holiday;

import org.springframework.data.domain.Pageable;

import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.feature.holiday.dto.CreateHolidayRequest;
import com.hrmanagement.feature.holiday.dto.HolidayResponse;
import com.hrmanagement.feature.holiday.dto.UpdateHolidayRequest;

public interface HolidayService {

    HolidayResponse create(CreateHolidayRequest request);

    HolidayResponse update(UpdateHolidayRequest request);

    HolidayResponse getById(Long id);

    /** Lists holidays. When year is not null, only holidays of that year. */
    ResultPaginationDTO getAll(Integer year, Pageable pageable);

    void delete(Long id);
}
