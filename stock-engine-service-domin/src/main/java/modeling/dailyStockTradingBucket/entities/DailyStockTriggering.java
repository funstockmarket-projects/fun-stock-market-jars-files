package modeling.dailyStockTradingBucket.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "daily_stock_triggering")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DailyStockTriggering {

    @Column(name = "stock_price_updated_uuid", unique = true, nullable = false, length = 36)
    private String stockPriceUpdatedUUID;

    @Id
    @Column(name = "stock_id", nullable = false)
    private Long stockId;

    @Column(name = "stock_symbol", nullable = false, length = 255)
    private String stockSymbol;

    @Column(name = "stock_exchange", length = 10, nullable = false)
    private String stockExchange;

    @Column(name = "stock_trading_start_time", nullable = false)
    private LocalDateTime stockTreadingStartTime;

    @Column(name = "stock_trading_end_time", nullable = false)
    private LocalDateTime stockTreadingEndTime;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stock_id", referencedColumnName = "stock_id", insertable = false, updatable = false)
    private FsmStocksBucket fsmStocksBucket;
}
