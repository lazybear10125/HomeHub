package com.buildingcare;

import com.buildingcare.controller.BuildingController;
import com.buildingcare.exception.GlobalExceptionHandler;
import com.buildingcare.service.BuildingService;
import com.buildingcare.service.ResidentDeactivationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class GlobalExceptionHandlerUnitTest {

    @Mock
    private BuildingService buildingService;

    @Mock
    private ResidentDeactivationService residentDeactivationService;

    @Test
    @DisplayName("24. Handle DataAccessException gracefully when database fails")
    void handleDatabaseFailureGracefully() throws Exception {
        when(buildingService.getAllFloors())
                .thenThrow(new DataAccessResourceFailureException("Simulated MySQL connection drop"));

        MockMvc mvc = MockMvcBuilders.standaloneSetup(new BuildingController(buildingService, residentDeactivationService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mvc.perform(get("/api/floors"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Lỗi kết nối hoặc xử lý cơ sở dữ liệu. Vui lòng thử lại sau"));
    }
}
