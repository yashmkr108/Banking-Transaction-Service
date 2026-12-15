package com.yash.banking_transaction_service.mapper;

import com.yash.banking_transaction_service.dto.UserResponse;
import com.yash.banking_transaction_service.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR
)
public interface UserMapper {
    UserResponse toResponse(User user);
}
