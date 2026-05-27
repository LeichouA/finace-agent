package com.finance.agent.core.agent;

import java.util.Objects;

/**
 * Parsed query contract for vendor gross-profit analysis requests.
 */
public class VendorQuerySpec {

    public enum AnalysisType {
        OVERVIEW,
        SUPPLIER_DETAIL,
        HALF_MONTH,
        SUPPLIER_HALF_MONTH,
        ANOMALY
    }

    private AnalysisType analysisType = AnalysisType.OVERVIEW;
    private String costPeriod;
    private Integer supplierId;
    private String supplierName;
    private Integer topN;

    public AnalysisType getAnalysisType() {
        return analysisType;
    }

    public void setAnalysisType(AnalysisType analysisType) {
        this.analysisType = analysisType;
    }

    public String getCostPeriod() {
        return costPeriod;
    }

    public void setCostPeriod(String costPeriod) {
        this.costPeriod = costPeriod;
    }

    public Integer getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(Integer supplierId) {
        this.supplierId = supplierId;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public void setSupplierName(String supplierName) {
        this.supplierName = supplierName;
    }

    public Integer getTopN() {
        return topN;
    }

    public void setTopN(Integer topN) {
        this.topN = topN;
    }

    public boolean requiresSupplier() {
        return (analysisType == AnalysisType.SUPPLIER_DETAIL || analysisType == AnalysisType.SUPPLIER_HALF_MONTH)
                && supplierId == null
                && (supplierName == null || supplierName.isBlank());
    }

    public boolean hasSupplier() {
        return supplierId != null || (supplierName != null && !supplierName.isBlank());
    }

    public String suggestedTool() {
        return switch (analysisType) {
            case SUPPLIER_DETAIL -> "getMedicineGrossProfit";
            case HALF_MONTH -> "getHalfMonthGrossProfitComparison";
            case SUPPLIER_HALF_MONTH -> "getSupplierHalfMonthGrossProfitDetail";
            case ANOMALY -> "getTopGrossProfitChangeSuppliers";
            case OVERVIEW -> "getGrossProfitAnalysis";
        };
    }

    @Override
    public String toString() {
        return "VendorQuerySpec{" +
                "analysisType=" + analysisType +
                ", costPeriod='" + costPeriod + '\'' +
                ", supplierId=" + supplierId +
                ", supplierName='" + supplierName + '\'' +
                ", topN=" + topN +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof VendorQuerySpec that)) {
            return false;
        }
        return analysisType == that.analysisType
                && Objects.equals(costPeriod, that.costPeriod)
                && Objects.equals(supplierId, that.supplierId)
                && Objects.equals(supplierName, that.supplierName)
                && Objects.equals(topN, that.topN);
    }

    @Override
    public int hashCode() {
        return Objects.hash(analysisType, costPeriod, supplierId, supplierName, topN);
    }
}
