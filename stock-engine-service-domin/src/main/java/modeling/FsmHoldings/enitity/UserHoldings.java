package modeling.FsmHoldings.enitity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import modeling.FsmHoldings.constants.TypeOfHoldingsAccount;
import modeling.fsmUsers.userEntity.FSM_Users;
import modeling.globalEnums.PerformanceStatus;
import modeling.globalEnums.RecordStatus;
import modeling.globalEnums.YesOrNoStatusFlag;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "holdings")
public class UserHoldings {

    @Id
    @Column(name = "holdings_userId", nullable = false)
    private Long id;

    @Column(name = "holdings_UUID", unique = true)
    private String holdingUUID;

    @Column(name = "user_name", nullable = false)
    private String userName;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_of_holdings_account", length = 30)
    private TypeOfHoldingsAccount typeOfHoldingsAccount = TypeOfHoldingsAccount.NORMAL_ACCOUNT;

    @Column(name = "stock_symbol", length = 10)
    private String stockSymbol;

    @Column(name = "total_stock_holdings")
    private Long totalStockHoldings = 0L;

    @Column(name = "total_investment", precision = 10, scale = 4)
    private BigDecimal totalInvestment = BigDecimal.ZERO;

    @Column(name = "current_value", precision = 10, scale = 4)
    private BigDecimal currentValue = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "stock_trading_status", length = 20)
    private YesOrNoStatusFlag stockTradingStatus = YesOrNoStatusFlag.Y;

    @Column(name = "holdings_opening_date_and_time")
    private LocalDateTime holdingsOpeningDateAndTime = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "holdings_active_status_code", length = 20)
    private PerformanceStatus accountStatus = PerformanceStatus.ACTIVE;

    @Column(name = "record_created_or_modified_date_time")
    private LocalDateTime recordCreatedOrModifiedDateTime = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "record_status", length = 10)
    private RecordStatus recordStatus = RecordStatus.ADDED;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "holdings_userId", referencedColumnName = "user_Id", insertable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_holdings_user"))
    private FSM_Users users;
}
