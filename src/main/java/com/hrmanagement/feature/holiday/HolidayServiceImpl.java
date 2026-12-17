package com.hrmanagement.feature.holiday;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.exception.DuplicateResourceException;
import com.hrmanagement.exception.LocalizedMessage;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.feature.holiday.dto.CreateHolidayRequest;
import com.hrmanagement.feature.holiday.dto.HolidayResponse;
import com.hrmanagement.feature.holiday.dto.UpdateHolidayRequest;
import com.hrmanagement.security.SecurityUtil;

import java.time.LocalDate;

@Service
public class HolidayServiceImpl implements HolidayService {

    private final HolidayRepository holidayRepository;

    public HolidayServiceImpl(HolidayRepository holidayRepository) {
        this.holidayRepository = holidayRepository;
    }

    @Override
    @Transactional
    public HolidayResponse create(CreateHolidayRequest request) {
        if (holidayRepository.existsByHolidayDate(request.holidayDate())) {
            throw new DuplicateResourceException("Holiday", "holidayDate", request.holidayDate());
        }
        Holiday holiday = new Holiday();
        holiday.setHolidayDate(request.holidayDate());
        holiday.setName(request.name().trim());
        return HolidayResponse.fromEntity(holidayRepository.save(holiday));
    }

    @Override
    @Transactional
    public HolidayResponse update(UpdateHolidayRequest request) {
        Holiday holiday = findOrThrow(request.id());
        if (holidayRepository.existsByHolidayDateAndIdNot(request.holidayDate(), request.id())) {
            throw new DuplicateResourceException("Holiday", "holidayDate", request.holidayDate());
        }
        holiday.setHolidayDate(request.holidayDate());
        holiday.setName(request.name().trim());
        return HolidayResponse.fromEntity(holidayRepository.save(holiday));
    }

    @Override
    public HolidayResponse getById(Long id) {
        return HolidayResponse.fromEntity(findOrThrow(id));
    }

    @Override
    public ResultPaginationDTO getAll(Integer year, Pageable pageable) {
        Page<Holiday> page;
        if (year == null) {
            page = holidayRepository.findAll(pageable);
        } else {
            validateYear(year);
            page = holidayRepository.findByHolidayDateBetween(
                    LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31), pageable);
        }
        return ResultPaginationDTO.fromPage(page.map(HolidayResponse::fromEntity));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Holiday holiday = findOrThrow(id);
        // Soft delete: row stays in DB, hidden by @SQLRestriction
        holiday.softDelete(SecurityUtil.getCurrentUserId().orElse(null));
    }

    private Holiday findOrThrow(Long id) {
        return holidayRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday", "id", id));
    }

    private void validateYear(int year) {
        if (year < 1 || year > 9999) {
            throw new InvalidRequestException(LocalizedMessage.of("error.holiday.year.range", String.valueOf(year)));
        }
    }
}
