package modeling.fsmBuckets.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import modeling.FsmStockExchange.entity.StockExchange;
import modeling.fsmUsers.userEntity.FSM_Users;
import modeling.globalEnums.CapType;
import modeling.globalEnums.PerformanceStatus;
import modeling.globalEnums.StockStatusInMarket;
import modeling.globalEnums.ProcessingStatus;
import modeling.globalEnums.RecordStatus;
import modeling.globalEnums.YesOrNoStatusFlag;
import modeling.trade.constants.StockAvailability;
import modeling.trade.entity.TradeOrder;

import java.time.DayOfWeek;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonIgnore;

@Data
@Setter 
@Getter
@Entity
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "fsm_stock_bucket", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"stock_symbol", "exchange_name"}, name = "uq_sb_symbol_exchange")
})
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class FSM_StockDetailsBucket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "bucket_id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    private Long bucketId;

    @Column(name = "bucket_uuid", nullable = false, unique = true, length = 36)
    @EqualsAndHashCode.Include
    private String bucketUuid;

    @Column(name = "instrument_key", unique = true, length = 255)
    private String instrument_key = "UNKNOWN";

    @Column(name = "stock_symbol", nullable = false, length = 255)
    private String stockSymbol;

    @Column(name = "stock_name", length = 255)
    private String stockName = "UNKNOWN";

    // Fixed: Database schema defines exchangeName as VARCHAR2(10), not Long
    @Column(name = "exchange_name", nullable = false, length = 10)
    private String exchangeName;

    @Column(name = "fsm_stock_identification", length = 87, unique = true, insertable = false, updatable = false)
    private String fsmStockIdentification;

    // Writable scalar foreign key IDs (Direct input supported)
    @Column(name = "stock_added_through_user_id", nullable = false)
    private Long stockAddedThroughUserId;

    @Column(name = "stock_register_with_trade_order_id", nullable = false, unique = true)
    private Long stockRegisterWithTradeOrderId;

    @Column(name = "is_stock_found_in_global_market", length = 1)
    @Enumerated(EnumType.STRING)
    private YesOrNoStatusFlag isStockFoundInGlobalMarket = YesOrNoStatusFlag.N;

    @Column(name = "listed_date_in_fsm")
    private LocalDateTime listedDateInFsm;

    @Column(name = "listed_day_in_fsm", length = 9)
    @Enumerated(EnumType.STRING)
    private DayOfWeek listedDayInFsm;

    @Column(name = "fsm_stock_processed_date_time", insertable = false)
    private LocalDateTime fsmStockProcessedDateTime;

    @Column(name = "fsm_stock_processed_day", length = 9, insertable = false)
    @Enumerated(EnumType.STRING)
    private DayOfWeek fsmStockProcessedDay;

    @Column(name = "stock_trading_start_time", nullable = false)
    private LocalDateTime stockTradingStartTime;

    @Column(name = "stock_trading_end_time", nullable = false)
    private LocalDateTime stockTradingEndTime;

    @Column(name = "cap_type", nullable = false, length = 5)
    @Enumerated(EnumType.STRING)
    private CapType capType = CapType.SMALL;

    @Column(name = "processing_status", length = 10)
    @Enumerated(EnumType.STRING)
    private ProcessingStatus processingStatus = ProcessingStatus.INPROGRESS;

    @Column(name = "is_stock_status_in_market", length = 9)
    @Enumerated(EnumType.STRING)
    private StockStatusInMarket isStockStatusInMarket = StockStatusInMarket.LISTED;

    @Column(name = "stock_status_in_fsm", length = 9)
    @Enumerated(EnumType.STRING)
    private PerformanceStatus stockStatusInFsm = PerformanceStatus.INACTIVE;

    @Column(name = "is_stock_delisted_market", length = 9)
    @Enumerated(EnumType.STRING)
    private StockStatusInMarket isStockDelistedMarket = StockStatusInMarket.DLISTED;

    @Column(name = "trading_status", length = 9)
    @Enumerated(EnumType.STRING)
    private PerformanceStatus tradingStatus = PerformanceStatus.INACTIVE;

    @Enumerated(EnumType.STRING)
    @Column(name = "stock_details_availability_from_broker", length = 20)
    private StockAvailability stockDetailsAvalibilityFromBroker = StockAvailability.UNAVALIBLE;

    @Column(name = "stock_approval_status", length = 10)
    @Enumerated(EnumType.STRING)
    private ProcessingStatus stockApprovalStatus = ProcessingStatus.INPROGRESS;

    @Column(name = "stock_approved_by_admin_id")
    private Long stockApprovedByAdminId;

    @Column(name = "stock_approved_date_time")
    private LocalDateTime stockApprovedDateTime;

    @Column(name = "stock_rejected_by_admin_id")
    private Long stockRejectedByAdminId;

    @Column(name = "stock_rejected_date_time")
    private LocalDateTime stockRejectedDateTime;

    @Column(name = "stock_rejection_reason", length = 255)
    private String stockRejectionReason;

    @Column(name = "record_creation_or_modified_date_time", insertable = false, updatable = false)
    private LocalDateTime recordCreationOrModifiedDateTime;

    @Column(name = "record_status", length = 10)
    @Enumerated(EnumType.STRING)
    private RecordStatus recordStatus = RecordStatus.ADDED;

    // --- Read-Only Relationships (Avoids write conflicts while allowing object navigation) ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stock_added_through_user_id", referencedColumnName = "user_Id", insertable = false, updatable = false)
    @JsonIgnore 
    private FSM_Users fsmUsers;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stock_approved_by_admin_id", referencedColumnName = "user_Id", insertable = false, updatable = false)
    @JsonIgnore
    private FSM_Users stockApprovalAdminDetails;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stock_rejected_by_admin_id", referencedColumnName = "user_Id", insertable = false, updatable = false)
    @JsonIgnore
    private FSM_Users stockRejectionAdminDetails;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stock_register_with_trade_order_id", referencedColumnName = "order_id", insertable = false, updatable = false)
    @JsonIgnore
    private TradeOrder tradeOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "exchange_name", referencedColumnName = "exchangeName", insertable = false, updatable = false)
    @JsonIgnore 
    private StockExchange stockExchange;
}