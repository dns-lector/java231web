package step.learning.java231web.data.dao;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import step.learning.java231web.data.dto.Cart;
import step.learning.java231web.data.dto.CartItem;
import step.learning.java231web.data.dto.ProductVersion;
import step.learning.java231web.services.db.IDbService;

/**
 *
 * @author Lector
 */
@Singleton
public class CartDao {    
    private final IDbService dbService;
    private final Logger logger; 
    
    @Inject
    public CartDao(IDbService dbService, Logger logger) {
        this.dbService = dbService;
        this.logger = logger;
    }
    
    public void cartToDb(Cart cart) throws SQLException {
        // оновлення (upsert) даних у БД за зразком cart
        String sql = "INSERT INTO cart_items(`cart_item_id`, `cart_id`, " +
        "`product_version_id`, `cart_item_quantity`, `cart_item_price`) " +
        "VALUES( ?, ?, ?, ?, 0 ) "+ 
        "ON DUPLICATE KEY UPDATE " +
        "cart_item_quantity = VALUES(`cart_item_quantity`)";
        try(PreparedStatement prep = dbService.getConnection().prepareStatement(sql)) {
            for(CartItem ci : cart.getCartItems()) {
                if(ci.getId() == null) {
                    ci.setId( UUID.randomUUID() );
                }
                prep.setString(1, ci.getId().toString());                
                prep.setString(2, cart.getId().toString());         
                prep.setString(3, ci.getProductVersionId().toString());
                prep.setInt(4, ci.getQuantity());

                prep.executeUpdate();
            }
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }        
        
        calculateCart(cart);
    }
    
    public Cart getCartById(String cartId) throws SQLException {
        String sql = "SELECT * FROM carts c "
                + "LEFT JOIN cart_items ci ON c.cart_id = ci.cart_id "
                + "LEFT JOIN product_versions pv ON ci.product_version_id = pv.product_version_id "
                + "LEFT JOIN products p ON pv.product_id = p.product_id "
                + "WHERE c.cart_id = ? ";
        try(PreparedStatement prep = dbService.getConnection().prepareStatement(sql)) {
            prep.setString(1, cartId);
            try( ResultSet rs = prep.executeQuery() ) {
                if(rs.next()) {
                    return Cart.fromResultSet(rs);
                }
                else return null;
            }            
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }     
    }
    
    public List<Cart> userCartHistory(UUID userId) throws SQLException {
        String sql = "SELECT * FROM carts c "
                + "LEFT JOIN cart_items ci ON c.cart_id = ci.cart_id "
                + "LEFT JOIN product_versions pv ON ci.product_version_id = pv.product_version_id "
                + "LEFT JOIN products p ON pv.product_id = p.product_id "
                + "WHERE c.user_id = ? "
                + "ORDER BY c.cart_id";
        try(PreparedStatement prep = dbService.getConnection().prepareStatement(sql)) {
            prep.setString(1, userId.toString());
            try( ResultSet rs = prep.executeQuery() ) {
                if(rs.next()) {
                    return Cart.listFromResultSet(rs);
                }
                else return new ArrayList<>();
            }            
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }     
    }
    
    public boolean updateCartStatus(UUID userId, byte status) throws SQLException {
        // true - у користувача є відкритий кошик
        // false - немає активного кошику
        Cart cart = getUserActiveCart(userId);
        if(cart == null) return false;
        String sql = "UPDATE carts SET cart_status = ?, "
                + "cart_close_at = CURRENT_TIMESTAMP WHERE cart_id = ?";
        try(PreparedStatement prep = dbService.getConnection().prepareStatement(sql)) {
            prep.setByte(1, status);
            prep.setString(2, cart.getId().toString());
            prep.executeUpdate();
            return true;
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }        
    }
    
    public Boolean deleteCartItem(UUID userId, String ciid) throws SQLException {
        Cart cart = getUserActiveCart(userId);
        if(cart == null) return false;
        String sql = "DELETE FROM cart_items WHERE cart_item_id = ?";
        try(PreparedStatement prep = dbService.getConnection().prepareStatement(sql)) {        
            prep.setString(1, ciid); 
            prep.executeUpdate();            
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }
        calculateCart( cart );
        return true;
    }
    
    public void updateCartItem(CartItem ci, long delta) throws SQLException {
        String sql = "UPDATE cart_items SET cart_item_quantity = cart_item_quantity + ? WHERE cart_item_id = ?";
        try(PreparedStatement prep = dbService.getConnection().prepareStatement(sql)) {
            prep.setLong(1, delta);            
            prep.setString(2, ci.getId().toString()); 
            prep.executeUpdate();            
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }
        calculateCart( ci.getCartId().toString() );
    }
    
    public String addToCart(UUID userId, ProductVersion pv) throws SQLException {
        Cart cart = getOrCreate(userId);
        if( cart.getCartItems()
                .stream()
                .anyMatch((ci) -> ci.getProductVersionId().equals(pv.getId()))
        ) {
            return null;
        }
        UUID id = UUID.randomUUID();
        String sql = "INSERT INTO cart_items(`cart_item_id`, `cart_id`, " +
        "`product_version_id`, `cart_item_quantity`, `cart_item_price`) " +
        "VALUES( ?, ?, ?, 1, ? )" ;
        try(PreparedStatement prep = dbService.getConnection().prepareStatement(sql)) {
            prep.setString(1, id.toString());            
            prep.setString(2, cart.getId().toString()); 
            prep.setString(3, pv.getId().toString());
            prep.setDouble(4, pv.getPrice());
            prep.executeUpdate();            
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }
        calculateCart(cart);
        return id.toString();
    }
    
    private void calculateCart(Cart cart) throws SQLException {
        calculateCart( cart.getId().toString() );
    }
    
    private void calculateCart(String cartId) throws SQLException {
        Cart cart;
        String sql = "SELECT * FROM carts c " +
            "LEFT JOIN cart_items ci ON c.cart_id = ci.cart_id " + 
            "LEFT JOIN product_versions pv ON ci.product_version_id = pv.product_version_id " +
            // "LEFT JOIN products p ON pv.product_id = p.product_id " +            
            // LEFT JOIN discounts ...
            "WHERE c.cart_id = ? " ;
        try(PreparedStatement prep = dbService.getConnection().prepareStatement(sql)) {
            prep.setString(1, cartId);
            try(ResultSet rs = prep.executeQuery()) {
                if(rs.next()) {
                    cart = Cart.fromResultSet(rs);
                }
                else return;
            }
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }
        double cartPrice = 0;
        sql = "UPDATE cart_items SET cart_item_price = ? WHERE cart_item_id = ?";
        try(PreparedStatement prep = dbService.getConnection().prepareStatement(sql)) {
            for(CartItem ci : cart.getCartItems()) {
                double cartItemPrice;
                // if(ci.getDiscount() == null)
                cartItemPrice = ci.getProductVersion().getPrice() * ci.getQuantity();
                // else ...
                
                prep.setDouble(1, cartItemPrice);
                prep.setString(2, ci.getId().toString());
                prep.executeUpdate();
                
                cartPrice += cartItemPrice;
            }
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }
        
        // if(cartPrice > 2000) {...}
        sql = "UPDATE carts SET cart_price = ? WHERE cart_id = ?";
        try(PreparedStatement prep = dbService.getConnection().prepareStatement(sql)) {
            prep.setDouble(1, cartPrice);
            prep.setString(2, cartId);
            prep.executeUpdate();
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }
    }
    
    public Cart getUserActiveCart(UUID userId) throws SQLException {
        String sql = "SELECT * FROM carts c " +
            "LEFT JOIN cart_items ci ON c.cart_id = ci.cart_id " + 
            "LEFT JOIN product_versions pv ON ci.product_version_id = pv.product_version_id " +
            "LEFT JOIN products p ON pv.product_id = p.product_id " +
            "WHERE c.cart_close_at IS NULL " +
            " AND c.user_id = ? " ;
        try(PreparedStatement prep = dbService.getConnection().prepareStatement(sql)) {
            prep.setString(1, userId.toString());
            try(ResultSet rs = prep.executeQuery()) {
                if(rs.next()) {
                    return Cart.fromResultSet(rs);
                }
                else return null;
            }
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }
    }
    
    public Cart createCart(UUID userId) throws SQLException {
        String sql = "INSERT INTO carts(cart_id, user_id) " +
            "VALUES( UUID(), ? )" ;
        try(PreparedStatement prep = dbService.getConnection().prepareStatement(sql)) {
            prep.setString(1, userId.toString());
            prep.executeUpdate();
            return getUserActiveCart(userId);
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }
    }
    
    public Cart getOrCreate(UUID userId) throws SQLException {
        Cart cart = getUserActiveCart(userId);
        if(cart == null) {
            cart = createCart(userId);
        }
        return cart;
    }
    
    public void createTable() throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS carts ("
                + "cart_id       CHAR(36)       NOT NULL  PRIMARY KEY,"
                + "user_id       CHAR(36)       NOT NULL,"
                + "cart_price    DECIMAL(18,2)  NOT NULL  DEFAULT 0,"
                + "cart_status   TINYINT            NULL,"
                + "cart_open_at  DATETIME       NOT NULL  DEFAULT CURRENT_TIMESTAMP,"
                + "cart_close_at DATETIME           NULL"
                + ")ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE utf8mb4_unicode_ci";
        try( Statement statement = dbService.getConnection().createStatement() ) {
            statement.executeUpdate(sql);
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }
        sql = "CREATE TABLE IF NOT EXISTS cart_items ("
                + "cart_item_id       CHAR(36)       NOT NULL  PRIMARY KEY,"
                + "cart_id            CHAR(36)       NOT NULL,"
                + "product_version_id CHAR(36)       NOT NULL,"
                + "cart_item_quantity INT                NULL,"
                + "cart_item_price    DECIMAL(18,2)  NOT NULL"
                + ")ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE utf8mb4_unicode_ci";
        try( Statement statement = dbService.getConnection().createStatement() ) {
            statement.executeUpdate(sql);
        }
        catch( SQLException ex ) {
            logger.log( Level.WARNING, sql, ex );
            throw ex;
        }
    }
}
