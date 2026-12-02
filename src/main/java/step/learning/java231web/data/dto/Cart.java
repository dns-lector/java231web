
package step.learning.java231web.data.dto;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 *
 * @author Lector
 */
public class Cart {
    private UUID id;
    private UUID userId;
    private Date openAt;
    private Date closeAt;
    private Integer status;   // 0 - dropped, 1 - checkout
    private double price;
    
    private List<CartItem> cartItems = new ArrayList<>();
    
    public static List<Cart> listFromResultSet(ResultSet rs) throws SQLException {
        List<Cart> carts = new ArrayList<>();
        boolean isNotEmpty = false;
        do {
            Cart cart = fromResultSet(rs, false);
            String cartId = cart.getId().toString();
            do {
                if( cartId.equals( rs.getString("cart_id") ) ) {                        
                    try { 
                        cart.cartItems.add( CartItem.fromResultSet(rs) ) ;
                    }
                    catch(SQLException ignored) {}
                }
                else break ;
                isNotEmpty = rs.next();
            } while(isNotEmpty);            
            carts.add(cart);
        } while(isNotEmpty);   
        
        return carts;
    }
    
    public static Cart fromResultSet(ResultSet rs) throws SQLException {
        return fromResultSet(rs, true);
    } 
     
    public static Cart fromResultSet(ResultSet rs, boolean isIncludeItems) throws SQLException {
        Timestamp t = rs.getTimestamp("cart_close_at");
        Object status = rs.getObject("cart_status");
        Cart cart = new Cart()
                .setId(UUID.fromString(rs.getString("cart_id")))
                .setUserId(UUID.fromString(rs.getString("user_id")))
                .setOpenAt(new Date(rs.getTimestamp("cart_open_at").getTime()))
                .setCloseAt(t == null ? null : new Date(t.getTime()))
                .setPrice(rs.getDouble("cart_price"))
                .setStatus(status == null ? null : (Integer)status)
                ;
        if(isIncludeItems) {
            try {
                do {
                    cart.cartItems.add( CartItem.fromResultSet(rs) ) ;
                } while(rs.next());
            }
            catch(SQLException | NullPointerException ignored) {}
        }
        return cart;
    }

    public Cart updateUrls(String prefix) {
        for(CartItem ci : this.getCartItems()) {
            ProductVersion pv = ci.getProductVersion();
            if(pv != null) {
                String imgUrl = pv.getImageUrl();
                if(imgUrl != null) {
                    pv.setImageUrl(prefix + imgUrl);
                }
                Product p = pv.getProduct();
                imgUrl = p.getImageUrl();
                if(imgUrl != null) {
                    p.setImageUrl(prefix + imgUrl);
                }
            }
        }
        return this;
    }
    
    public List<CartItem> getCartItems() {
        return cartItems;
    }

    public Cart setCartItems(List<CartItem> cartItems) {
        this.cartItems = cartItems;
        return this;
    }

    public UUID getId() {
        return id;
    }

    public Cart setId(UUID id) {
        this.id = id;
        return this;
    }

    public UUID getUserId() {
        return userId;
    }

    public Cart setUserId(UUID userId) {
        this.userId = userId;
        return this;
    }

    public Date getOpenAt() {
        return openAt;
    }

    public Cart setOpenAt(Date openAt) {
        this.openAt = openAt;
        return this;
    }

    public Date getCloseAt() {
        return closeAt;
    }

    public Cart setCloseAt(Date closeAt) {
        this.closeAt = closeAt;
        return this;
    }

    public Integer getStatus() {
        return status;
    }

    public Cart setStatus(Integer status) {
        this.status = status;
        return this;
    }

    public double getPrice() {
        return price;
    }

    public Cart setPrice(double price) {
        this.price = price;
        return this;
    }
    
    
}

/*
Cart: кошик споживача
1) Авторизація
2) Структура: кошик та деталізація
[Cart]             [cart_items]
cart_id             cart_item_id
user_id             cart_id
cart_open_at        product_version_id 
cart_close_at       cart_item_quantity
cart_status         cart_item_price
cart_price
*/