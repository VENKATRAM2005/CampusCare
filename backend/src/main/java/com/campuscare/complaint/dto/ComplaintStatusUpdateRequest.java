package com.campuscare.complaint.dto;

import com.campuscare.complaint.entity.ComplaintStatus;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = false)
public class ComplaintStatusUpdateRequest {

    @NotNull(message = "Status is required")
    private ComplaintStatus status;

    @Size(max = 2000, message = "Remarks must be at most 2000 characters")
    private String remarks;

    @JsonAnySetter
    void rejectUnknownField(String key, Object value) {
        throw new com.campuscare.exception.BadRequestException(
                "Unrecognized or disallowed field: " + key);
    }
}
