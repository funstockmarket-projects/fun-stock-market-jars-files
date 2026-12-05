package modeling.trade.entity;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import modeling.globalEnums.YesOrNoStatusFlag;
import modeling.FsmBroker.entity.Broker;
import modeling.FsmStockExchange.entity.StockExchange;
import modeling.fsmBuckets.entities.FSM_StockDetailsBucket;
import modeling.fsmUsers.userEntity.FSM_Users;
import modeling.globalEnums.PerformanceStatus;
import modeling.globalEnums.RecordStatus;
import modeling.trade.constants.OrderStatus;
import modeling.trade.constants.OrderWindow;
import modeling.trade.constants.StockAvailability;
import modeling.trade.constants.TradeOrderType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonManagedReference;

@Entity
@Table(name = "trade_orders")
@Getter
@Setter
@NoArgsConstructor
@ToString(exclude = "clearingTradeOrder")
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class TradeOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "order_id", nullable = false, updatable = false)
    @EqualsAndHashCode.Include
    private Long orderId;
    @Column(name = "order_uuid", nullable = false, unique = true, length = 36, updatable = false)
    @EqualsAndHashCode.Include
    private String orderUuid;
    @Column(name = "user_id", nullable = false)
    private Long userId;
    @Column(name = "exchange_id", nullable = false)
    private Long exchangeId;
    @Column(name = "stock_bucket_id_in_fsm")
    private Long stockBucketIdInFsm;
    @Column(name = "stock_symbol", nullable = false, length = 50)
    private String stockSymbol;
    @Column(name = "quantity", nullable = false)
    private Long quantity = 0L;
    @Column(name = "trade_at", precision = 15, scale = 2, nullable = false)
    private BigDecimal tradeAt = BigDecimal.ZERO;
    @Column(name = "broker_id", nullable = false)
    private Long brokerId;
    @Enumerated(EnumType.STRING)
    @Column(name = "order_window", nullable = false, length = 10)
    private OrderWindow orderWindow;
    @Column(name = "original_trade_order_uuid", length = 36)
    private String orginalTradeOrderUUID;
    @Enumerated(EnumType.STRING)
    @Column(name = "trade_order_type", nullable = false, length = 10)
    private TradeOrderType tradeOrderType = TradeOrderType.OBSERVABLE;
    @Enumerated(EnumType.STRING)
    @Column(name = "trade_clearing_process_done", length = 1)
    private YesOrNoStatusFlag tradeClearingProcessDone = YesOrNoStatusFlag.N;
    @Column(name = "trade_order_business_date_time")
    private LocalDateTime tradeOrderBusinessDateTime = LocalDateTime.now();
    @Column(name = "trade_order_date_in_broker_account")
    private LocalDateTime tradeOrderDateInBrokerAccount = LocalDateTime.now();
    @Column(name = "fsm_trade_order_register_date_time")
    private LocalDateTime fsmTradeOrderRegesterDateTime = LocalDateTime.now();
    @Enumerated(EnumType.STRING)
    @Column(name = "trade_order_status_in_original_broker_account", nullable = false, length = 20)
    private OrderStatus tradeOrderStatusInOriginalBrokerAccount = OrderStatus.PENDING;
    @Enumerated(EnumType.STRING)
    @Column(name = "trade_order_status_in_fsm_account", length = 20)
    private OrderStatus tradeOrderStatusInFsmAccount = OrderStatus.PENDING;
    @Enumerated(EnumType.STRING)
    @Column(name = "stock_details_availability_in_fsm", length = 20)
    private StockAvailability stockDetailsAvalibilityInFsm = StockAvailability.UNAVALIBLE;
    @Enumerated(EnumType.STRING)
    @Column(name = "stock_approved_status_in_fsm", length = 20)
    private PerformanceStatus stockApprovedStatusInFsm = PerformanceStatus.PENDING;
    @Column(name = "fsm_stock_description", length = 255)
    private String fsmStockDescription;
    @Enumerated(EnumType.STRING)
    @Column(name = "record_status", length = 10, nullable = false)
    private RecordStatus recordStatus = RecordStatus.ADDED;
    @Column(name = "record_created_or_modified_date_time", insertable = false, updatable = false)
    private LocalDateTime recordCreatedOrModifiedDateTime;
    @Column(name = "clearing_business_date")
    private LocalDateTime clearingBusinessDate = LocalDateTime.now();
    @JsonManagedReference 
    @ManyToOne (fetch = FetchType.LAZY)
    @JoinColumn(name = "exchange_id", referencedColumnName = "exchangeId", insertable = false, updatable = false)
    private StockExchange stockExchange;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "user_Id", insertable = false, updatable = false)
    @JsonManagedReference  
    private FSM_Users fsmUsers;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "broker_id", referencedColumnName = "brokerId", insertable = false, updatable = false)
    @JsonManagedReference 
    private Broker broker;
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "trade_order_id")
    @JsonManagedReference 
    private List<ClearingTradeOrder> clearingTradeOrder;
    @OneToOne (fetch = FetchType.LAZY)
    @JoinColumn(name = "stock_bucket_id_in_fsm", referencedColumnName = "bucketId", insertable = false, updatable = false)
    @JsonManagedReference
    private FSM_StockDetailsBucket stockDetailsBucket;

}
