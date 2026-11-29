package modeling.fsmUsers.userEntity;

import jakarta.persistence.*;
import lombok.Data;
import modeling.fsmUsers.constants.AccountType;
import modeling.fsmUsers.constants.UserActiveStatusCode;
import modeling.fsmUsers.constants.UserStatus;
import modeling.fsmUsers.constants.UserType;
import modeling.globalEnums.RecordStatus;

import java.time.LocalDateTime;

@Table(name = "fun_market_users")
@Entity
@Data
public class FSM_Users {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_Id", nullable = false)
    private long id;

    @Column(name = "user_UUID", unique = true, nullable = false)
    private String userUuid;

    @Column(name = "funmarket_policy_id", nullable = false)
    private String funmarketPolicyId;

    @Column(name = "user_name", unique = true, nullable = false)
    private String userName;

    @Column(name = "password")
    private String password;

    @Column(name = "email", unique = true, nullable = false)
    private String email;

    @Column(name = "mobile_number", unique = true, nullable = false)
    private Long mobileNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "user_status", length = 20)
    private UserStatus userStatus = UserStatus.ACTIVE;

    @Enumerated(EnumType.STRING)
    @Column(name = "user_type", length = 20)
    private UserType userType = UserType.STOCK_HOLDER;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", length = 20)
    private AccountType accountType = AccountType.FREE_USER;

    @Enumerated(EnumType.STRING)
    @Column(name = "user_active_status_code", length = 5)
    private UserActiveStatusCode userActiveStatusCode = UserActiveStatusCode.A;

    @Column(name = "account_opening_time", nullable = false)
    private LocalDateTime accountOpeningTime = LocalDateTime.now();

    @Column(name = "account_closing_date_time")
    private LocalDateTime accountClosingDateTime;

    @Column(name = "record_created_or_modified_date_time", nullable = false)
    private LocalDateTime recordCreatedOrModifiedDateTime = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "record_status", length = 10)
    private RecordStatus recordStatus = RecordStatus.ADDED;
}
