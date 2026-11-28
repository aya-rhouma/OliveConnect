package isims.oliveconnect.dto;

import java.util.Map;

/** Décrit la correspondance entre les colonnes du CSV Open Data et le modèle statistique commun. */
public record OpenDataImportMappingDto(String dataset, Map<String, String> columns, String unit) {}
