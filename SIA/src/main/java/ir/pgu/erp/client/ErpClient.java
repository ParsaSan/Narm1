package ir.pgu.erp.client;

public interface ErpClient {
    ErpWorkbook fetchWorkbook(String username, String password);
}