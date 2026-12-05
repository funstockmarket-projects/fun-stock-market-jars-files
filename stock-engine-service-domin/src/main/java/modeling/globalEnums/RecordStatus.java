package modeling.globalEnums;

import lombok.Getter;

@Getter
public enum RecordStatus {
    ADDED("ADDED"),
    REMOVED("REMOVED"),
    MODIFIED("MODIFIED");

    private final String value;


    RecordStatus(String value) {
        this.value = value;
    }
}
