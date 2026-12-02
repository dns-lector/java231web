package step.learning.java231web.data.dto;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/**
 *
 * @author Lector
 */
public class CartItem {
    private UUID id;
    private UUID cartId;
    private UUID productVersionId;
    private int quantity;
    private double price;
    
    private ProductVersion productVersion;
    
    public static CartItem fromResultSet(ResultSet rs) throws SQLException {
        CartItem res = new CartItem()
                .setId(UUID.fromString(rs.getString("cart_item_id")))
                .setCartId(UUID.fromString(rs.getString("cart_id")))
                .setProductVersionId(UUID.fromString(rs.getString("product_version_id")))
                .setQuantity(rs.getInt("cart_item_quantity"))
                .setPrice(rs.getDouble("cart_item_price"))
                ;
        try { 
            ProductVersion pv = ProductVersion.fromResultSet(rs);
            res.setProductVersion(pv); 
        }
        catch(SQLException ignored) {}
        
        return res;
    }

    public ProductVersion getProductVersion() {
        return productVersion;
    }

    public CartItem setProductVersion(ProductVersion productVersion) {
        this.productVersion = productVersion;
        return this;
    }

    public UUID getId() {
        return id;
    }

    public CartItem setId(UUID id) {
        this.id = id;
        return this;
    }

    public UUID getCartId() {
        return cartId;
    }

    public CartItem setCartId(UUID cartId) {
        this.cartId = cartId;
        return this;
    }

    public UUID getProductVersionId() {
        return productVersionId;
    }

    public CartItem setProductVersionId(UUID productVersionId) {
        this.productVersionId = productVersionId;
        return this;
    }

    public int getQuantity() {
        return quantity;
    }

    public CartItem setQuantity(int quantity) {
        this.quantity = quantity;
        return this;
    }

    public double getPrice() {
        return price;
    }

    public CartItem setPrice(double price) {
        this.price = price;
        return this;
    }
    
    
}
