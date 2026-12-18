package com.campuscare.complaint.dto;

import com.campuscare.complaint.entity.ComplaintCategory;
import com.campuscare.complaint.entity.ComplaintPriority;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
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
public class ComplaintCreateRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 200, message = "Title must be at most 200 characters")
    private String title;

    @NotBlank(message = "Description is required")
    @Size(max = 2000, message = "Description must be at most 2000 characters")
    private String description;

    @NotNull(message = "Category is required")
    private ComplaintCategory category;

    private ComplaintPriority priority;

    @Size(max = 5000, message = "Image URL must be at most 5000 characters")
    private String imageUrl;

    @JsonAnySetter
    void rejectUnknownField(String key, Object value) {
        throw new com.campuscare.exception.BadRequestException(
                "Unrecognized or disallowed field: " + key);
    }
}
