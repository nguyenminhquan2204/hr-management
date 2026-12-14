package com.hrmanagement.feature.holiday;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;

import com.hrmanagement.common.TestDataFactory;
import com.hrmanagement.dto.ResultPaginationDTO;
import com.hrmanagement.exception.DuplicateResourceException;
import com.hrmanagement.exception.InvalidRequestException;
import com.hrmanagement.exception.ResourceNotFoundException;
import com.hrmanagement.feature.holiday.dto.CreateHolidayRequest;
import com.hrmanagement.feature.holiday.dto.HolidayResponse;
import com.hrmanagement.feature.holiday.dto.UpdateHolidayRequest;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HolidayServiceImplTest {

    private static final LocalDate DATE = LocalDate.of(2026, 9, 2);

    @Mock
    private HolidayRepository holidayRepository;

    @InjectMocks
    private HolidayServiceImpl holidayService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private Holiday holiday(Long id, LocalDate date, String name) {
        Holiday h = new Holiday();
        h.setId(id);
        h.setHolidayDate(date);
        h.setName(name);
        return h;
    }

    // ========== create ==========

    @Test
    @DisplayName("create - success: saves and returns response")
    void create_success_returnsResponse() {
        when(holidayRepository.existsByHolidayDate(DATE)).thenReturn(false);
        when(holidayRepository.save(any(Holiday.class))).thenReturn(holiday(1L, DATE, "National Day"));

        HolidayResponse response = holidayService.create(new CreateHolidayRequest(DATE, "  National Day "));

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.holidayDate()).isEqualTo(DATE);
        assertThat(response.name()).isEqualTo("National Day");
    }

    @Test
    @DisplayName("create - 409: same date already exists, nothing saved")
    void create_duplicateDate_throws() {
        when(holidayRepository.existsByHolidayDate(DATE)).thenReturn(true);

        assertThatThrownBy(() -> holidayService.create(new CreateHolidayRequest(DATE, "X")))
                .isInstanceOf(DuplicateResourceException.class);
        verify(holidayRepository, never()).save(any());
    }

    // ========== update ==========

    @Test
    @DisplayName("update - success: changes date and name")
    void update_success_changesFields() {
        Holiday existing = holiday(1L, DATE, "Old");
        when(holidayRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(holidayRepository.existsByHolidayDateAndIdNot(DATE.plusDays(1), 1L)).thenReturn(false);
        when(holidayRepository.save(existing)).thenReturn(existing);

        HolidayResponse response = holidayService.update(new UpdateHolidayRequest(1L, DATE.plusDays(1), "New"));

        assertThat(response.holidayDate()).isEqualTo(DATE.plusDays(1));
        assertThat(response.name()).isEqualTo("New");
    }

    @Test
    @DisplayName("update - 404: holiday not found")
    void update_notFound_throws() {
        when(holidayRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> holidayService.update(new UpdateHolidayRequest(9L, DATE, "X")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("update - 409: date belongs to another holiday")
    void update_dateUsedByOther_throws() {
        when(holidayRepository.findById(1L)).thenReturn(Optional.of(holiday(1L, DATE, "A")));
        when(holidayRepository.existsByHolidayDateAndIdNot(DATE.plusDays(1), 1L)).thenReturn(true);

        assertThatThrownBy(() -> holidayService.update(new UpdateHolidayRequest(1L, DATE.plusDays(1), "A")))
                .isInstanceOf(DuplicateResourceException.class);
        verify(holidayRepository, never()).save(any());
    }

    // ========== getById ==========

    @Test
    @DisplayName("getById - 404: holiday not found")
    void getById_notFound_throws() {
        when(holidayRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> holidayService.getById(9L)).isInstanceOf(ResourceNotFoundException.class);
    }

    // ========== getAll ==========

    @Test
    @DisplayName("getAll - without year: lists all")
    void getAll_noYear_listsAll() {
        Pageable pageable = PageRequest.of(0, 20);
        when(holidayRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(holiday(1L, DATE, "A")), pageable, 1));

        ResultPaginationDTO result = holidayService.getAll(null, pageable);

        assertThat(result.result()).hasSize(1);
        assertThat(result.meta().total()).isEqualTo(1);
    }

    @Test
    @DisplayName("getAll - with year: filters from 01-01 to 12-31 of that year")
    void getAll_withYear_filtersByYear() {
        Pageable pageable = PageRequest.of(0, 20);
        when(holidayRepository.findByHolidayDateBetween(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), pageable))
                .thenReturn(new PageImpl<>(List.of(holiday(1L, DATE, "A")), pageable, 1));

        ResultPaginationDTO result = holidayService.getAll(2026, pageable);

        assertThat(result.result()).hasSize(1);
        verify(holidayRepository, never()).findAll(any(Pageable.class));
    }

    @Test
    @DisplayName("getAll - 400: year out of range")
    void getAll_invalidYear_throws() {
        assertThatThrownBy(() -> holidayService.getAll(0, PageRequest.of(0, 20)))
                .isInstanceOf(InvalidRequestException.class);
    }

    // ========== delete ==========

    @Test
    @DisplayName("delete - soft deletes with the caller's user id")
    void delete_success_softDeletes() {
        Holiday existing = holiday(1L, DATE, "A");
        when(holidayRepository.findById(1L)).thenReturn(Optional.of(existing));
        TestDataFactory.actAsUser(7L);

        holidayService.delete(1L);

        assertThat(existing.isDeleted()).isTrue();
        assertThat(existing.getDeletedBy()).isEqualTo(7L);
    }

    @Test
    @DisplayName("delete - 404: holiday not found")
    void delete_notFound_throws() {
        when(holidayRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> holidayService.delete(9L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
