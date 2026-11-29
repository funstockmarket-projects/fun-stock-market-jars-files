package modeling.dailyStockTradingBucket.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import modeling.FsmStockExchange.entity.StockExchange;
import modeling.dailyStockTradingBucket.enums.PriceStatus;
import modeling.fsmBuckets.entities.FSM_StockDetailsBucket;
import modeling.globalEnums.PerformanceStatus;
import modeling.globalEnums.RecordStatus;

import java.time.LocalDateTime;

@Entity
@Table(name = "fsm_stocks_bucket")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class FsmStocksBucket {

    @Column(name = "stock_uuid", unique = true, nullable = false, length = 36, updatable = false)
    private String stockUuid;

    @Id
    @Column(name = "stock_id", nullable = false)
    private Long stockId;

    @Column(name = "stock_symbol", nullable = false, length = 255)
    private String stockSymbol;

    @Column(name = "exchange_name", length = 10, nullable = false)
    private String exchangeName;

    @Enumerated(EnumType.STRING)
    @Column(name = "stock_status", nullable = false, length = 20)
    private PerformanceStatus stockStatus = PerformanceStatus.INACTIVE;

    @Column(name = "stock_trading_start_time", nullable = false)
    private LocalDateTime stockTreadingStartTime;

    @Column(name = "stock_trading_end_time", nullable = false)
    private LocalDateTime stockTreadingEndTime;

    @Column(name = "current_traded_date")
    private LocalDateTime currentTradedDate;

    @Column(name = "current_traded_day")
    private String currentTradedDay;

    @Column(name = "last_traded_date")
    private LocalDateTime lastTradedDate;

    @Column(name = "last_traded_day")
    private String lastTradedDay;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_trading_day_price_status", length = 10)
    private PriceStatus lastTreadingDayPriceStatus = PriceStatus.UP;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_trading_day_price_status", length = 10)
    private PriceStatus currentTreadinfDayPriceStatus = PriceStatus.UP;

    @Enumerated(EnumType.STRING)
    @Column(name = "record_status", nullable = false, length = 10)
    private RecordStatus recordStatus = RecordStatus.ADDED;

    @Column(name = "record_created_or_modified_date_time")
    private LocalDateTime recordCreatedOrModifiedDateTime;

    // Relationships
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stock_id", referencedColumnName = "bucket_id", insertable = false, updatable = false)
    private FSM_StockDetailsBucket stockDetailsBucket;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "exchange_name", referencedColumnName = "exchangeName", insertable = false, updatable = false)
    private StockExchange stockExchange;
}
