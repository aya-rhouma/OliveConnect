package isims.oliveconnect.entity.enums;

/** Origine commune des données saisies, simulées ou importées. */
public enum DataOrigin {
    USER_ENTRY, SYNTHETIC,                 // saisie et démo
    NASA_POWER, OPEN_DATA_TN,              // imports du lot 3
    INS, INM, FAOSTAT, OSM                 // autres sources citées dans le guide de données (§4.4)
}
