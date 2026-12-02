package step.learning.java231web.servlets;

import com.google.gson.Gson;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import step.learning.java231web.data.dao.CartDao;
import step.learning.java231web.data.dao.ProductVersionDao;
import step.learning.java231web.data.dto.Cart;
import step.learning.java231web.data.dto.CartItem;
import step.learning.java231web.data.dto.Product;
import step.learning.java231web.data.dto.ProductVersion;
import step.learning.java231web.data.dto.UserAccess;
import step.learning.java231web.data.models.CartTypeModel;
import step.learning.java231web.rest.RestMeta;
import step.learning.java231web.rest.RestResponse;

/**
 * Робота з кошиком споживача
 * @author Lector
 */
@Singleton
public class CartServlet extends HttpServlet {
    private final CartDao cartDao;
    private final ProductVersionDao productVersionDao;
    private final Gson gson;
    private UUID userId;
    private final RestMeta meta = new RestMeta()            
        .setManipulations( new String[]{ "GET", "POST", "DELETE", "PATCH" } )
        .setLinks( new HashMap<>( Map.ofEntries(
            Map.entry("ActiveCart", "GET /cart"),
            Map.entry("AddProductVersion", "POST /cart?pvid={product-version-id}"),
            Map.entry("UpdateCartItemQuantity", "PATCH /cart?ciid={cart-item-id}&inc={delta}"),
            Map.entry("DropCartItem", "DELETE /cart?ciid={cart-item-id}"),
            Map.entry("DropActiveCart", "DELETE /cart?status=0"),
            Map.entry("CheckoutActiveCart", "DELETE /cart?status=1")
        )));

    @Inject
    public CartServlet(CartDao cartDao, Gson gson, step.learning.java231web.data.dao.ProductVersionDao productVersionDao) {
        this.cartDao = cartDao;
        this.gson = gson;
        this.productVersionDao = productVersionDao;
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        userId = null;
        UserAccess ua = (UserAccess) req.getAttribute("auth");
        meta.setServerTime( System.currentTimeMillis() )
            .setServiceName( "API 'User carts'" );        
        resp.setContentType("application/json");
        if(ua == null) {
            resp.getWriter().print( gson.toJson(                
                    RestResponse.Unauthorized(meta, null)));
        }
        else {
            userId = ua.getUserId();
            super.service(req, resp);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String pathInfo = req.getPathInfo();
        RestResponse restResponse;
        if(pathInfo == null) {
            restResponse = this.getOpenCart(req);
        }
        else {
            String[] pathParts = pathInfo.split("/");
            // Оскільки шлях завжди починається з "/", нульовий елемент
            // масиву завжи буде порожнім
            restResponse = switch (pathParts[1]) {
                case "" -> this.getOpenCart(req);
                case "history" -> this.getCartHistory();
                case "id" -> pathParts.length < 3 
                    ? RestResponse.BadRequest(
                            meta.setDataType("string"), 
                            "Path invalid: /cart/id/{id} required")
                    : this.getCartById( pathParts[2], req );
                case "repeat" -> pathParts.length < 3 
                    ? RestResponse.BadRequest(
                            meta.setDataType("string"), 
                            "Path invalid: /cart/repeat/{id} required")
                    : this.repeatCartById( pathParts[2], req );
                default -> RestResponse.NotFound(
                    meta.setDataType("string"),                                                
                    "Path not found: " + pathInfo);
            };
        }
        resp.getWriter().print( gson.toJson( restResponse ) ) ;
    }
    
    private RestResponse repeatCartById(String id, HttpServletRequest req) {
        // Якщо у користувача немає активного кошику або цей кошик порожній,
        // то переносимо замовлення до нового кошику.
        // Якщо у кошику щось є, то
        //  якщо у кошику є те, чого немає у замовленні, то лишаємо
        //  якщо є, то 
        //    якщо кількість у кошику менша за замовлення, то збільшуємо
        //    якщо більша, то лишаємо більшу кількість
        meta.setParameters( Map.of("id", id) );
        Cart cart ;
        Cart activeCart ;
        try {
            cart = cartDao.getCartById(id);
            activeCart = cartDao.getOrCreate(userId);
        }
        catch( SQLException ignored ) {
            return RestResponse.ErrorInternal(meta, null);
        }
        if(cart == null) {
            return RestResponse.NotFound(meta, null);
        }
        //if( Objects.equals(cart.getStatus(), 0) ) {
            // TODO: видаляти старий кошик, якщо він відновлений
            //       реалізувати роботу кнопок зміни кількості у кошику
            //       фронтенд: обробити відповідь щодо відсутнього товару
        //} else 
        {
            for( CartItem ci : cart.getCartItems() ) {
                CartItem aci = activeCart
                        .getCartItems()
                        .stream()
                        .filter((c) -> c.getProductVersionId().equals(ci.getProductVersionId()))
                        .findFirst()
                        .orElse(null);

                if(aci == null) {
                    activeCart.getCartItems().add( ci.setId(null) );
                }
                else {
                    int cnt = Math.max(aci.getQuantity(), ci.getQuantity());
                    // TODO: перевірити чи доступний товар та така кількість товару
                    aci.setQuantity( cnt );
                }
            }
            try {
                cartDao.cartToDb(activeCart);
            }
            catch( SQLException ignored ) {
                return RestResponse.ErrorInternal(meta, null);
            }
        }
        return RestResponse.Ok( meta, getActiveCart(req) );
    }
    /*
    Д.З. (фронтенд) Оновити картки  товарів (/section/gaming-joystick)
    якщо у товара лише одна версія, то залишити кнопку "придбати"
    якщо версій декілька, то виводити їх кількість, кнопку не виводити
    */
    
    private RestResponse getCartById(String id, HttpServletRequest req) {
        meta.setParameters(Map.of("id", id));
        Cart cart ;
        try {
            cart = cartDao.getCartById(id);
        }
        catch(SQLException ignored) {
            return RestResponse.ErrorInternal(meta, null);
        }
        if(cart == null) {
            return RestResponse.NotFound(meta, null);
        }
        // Д.З. CartServlet::getCartById - додати перевірку того,
        // що кошик з даним id належить авторизованому користувачеві
        // інакше повертати 403
        return RestResponse.Ok(
                meta, 
                CartTypeModel.fromCart(
                        cart.updateUrls( StorageServlet.getPathPrefix(req) )
                )
        );
    }
    
    private RestResponse getOpenCart(HttpServletRequest req) {        
        Cart activeCart = getActiveCart(req);        
        meta.setDataType(activeCart == null ? "null" : "object");
        return RestResponse.Ok(meta, getActiveCart(req));
    }
    
    private RestResponse getCartHistory() {
        try {
            return RestResponse.Ok(meta, 
                    cartDao.userCartHistory(userId)
                    .stream()
                    .map( CartTypeModel::fromCart )
                    .sorted( Comparator.comparing( CartTypeModel::getCreateDt ).reversed() )
                    .toArray()
            );
            /*
            Д.З. Скоригувати поля imageUrl для товару та товарної версії
            у сервісі історії кошиків, включивши до них повне посилання
            на відповідне зображення. Прикласти скріншоти відповіді сервісу
            на яких відно відповідні посилання.
            */
        }
        catch(SQLException ignored) {
            return RestResponse.ErrorInternal(meta, null);
        }
    }
    
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // прийом товару (версії) та додавання до кошику
        // - якщо немає активного кошику, то створюємо новий
        // - якщо є активний кошик, то перевіряємо чи є в ньому цей товар
        //  = якщо є, то вживаємо статус 208 "Already Reported"
        //  = якщо ні, то створюємо CartItem з відповідним товаром
        RestResponse restResponse = null;
        meta.setServiceName( meta.getServiceName() + ": Add Product Version");
        // перевіряємо чи є в запиті параметр pvid
        String pvid = req.getParameter("pvid");
        if(pvid == null) {
            restResponse = RestResponse.QueryParamMissed(
                    meta.setDataType("string"), 
                    "'pvid' - product version id"
            );
        }
        else {
            // перевіряємо чи є такий товар з pvid
            ProductVersion pv = null;
            boolean isQueryOk;
            try {
                pv = productVersionDao.getById(pvid);
                isQueryOk = true;
            } 
            catch (SQLException ex) {
                restResponse = RestResponse.ErrorInternal(
                    meta.setDataType("null"), 
                    null
                );
                isQueryOk = false;
            }
            
            if(isQueryOk) {                
                if(pv == null) {
                    restResponse = RestResponse.NotFound(
                        meta.setDataType("null"), 
                        null
                    );
                }
                else if(pv.getDeletedAt() != null) {
                    restResponse = RestResponse.Unprocessable(
                        meta.setDataType("string"), 
                        "Product version deleted"
                    );
                }
                else if(pv.getStock() == 0) {
                    restResponse = RestResponse.Unprocessable(
                        meta.setDataType("string"), 
                        "Product out of stock"
                    );
                }
                else {
                    String cartItemId;
                    try {
                        cartItemId = cartDao.addToCart(userId, pv);
                        if(cartItemId == null) {
                            restResponse = RestResponse.AlreadyReported(
                                    meta.setDataType("string"), 
                                    "Product is already in cart"
                            );
                        }
                        else {
                            restResponse = RestResponse.Ok(
                                    meta.setDataType("object"), 
                                    getActiveCart(req)
                            );
                        }
                    } 
                    catch (SQLException ex) {
                        restResponse = RestResponse.ErrorInternal(
                            meta.setDataType("null"), 
                            null
                        );
                    }                    
                }
            }
        }
        
        resp.getWriter().print( gson.toJson( restResponse ) );
    }

    @Override
    protected void doPatch(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        RestResponse restResponse = null;
         meta.setServiceName( meta.getServiceName() + ": Update Cart Item Quantity");
        // перевіряємо чи є в запиті параметри ciid та inc
        String ciid = req.getParameter("ciid");
        String inc = req.getParameter("inc");
        int delta = 0;
        CartItem item = null;
        boolean isProcessOk = false;
        
        if(ciid == null) {
            restResponse = RestResponse.QueryParamMissed(
                    meta.setDataType("string"), 
                    "'ciid' - cart item id"
            );
        }
        else if(inc == null) {
            restResponse = RestResponse.QueryParamMissed(
                    meta.setDataType("string"), 
                    "'inc' - delta to change quantity"
            );
        }
        else {
            try { 
                delta = Integer.parseInt(inc);
                if( delta == 0 ) {
                    throw new NumberFormatException();                            
                }
            }
            catch(NumberFormatException ignore) {
                restResponse = RestResponse.ParameterInvalid(
                        meta.setDataType("string"), 
                        "'inc' - must be non-zero integer"
                );
            }
        }
        
        if( delta != 0 ) {
            // перевіряємо чи є відповідний cart item,
            // що він належить авторизованому користувачеві,
            // що кількість товару з урахуванням delta є прийнятною
            Cart cart = getActiveCart(req);
            if(cart == null) {
                restResponse = RestResponse.Unprocessable(
                        meta.setDataType("string"), 
                        "User has no opened cart"
                );
            }
            else {
                item = cart.getCartItems()
                        .stream()
                        .filter((ci) -> ci.getId().toString().equals(ciid))
                        .findFirst()
                        .orElse(null);
                if(item == null) {
                    restResponse = RestResponse.Unprocessable(
                        meta.setDataType("string"), 
                        "User has no item in cart"
                    );
                }
            }
        }
        
        if( item != null ) {
            isProcessOk = false;
            ProductVersion pv = item.getProductVersion();
            if( pv == null ) {
                restResponse = RestResponse.ErrorInternal(
                    meta.setDataType("string"), 
                    "Error extraction ProductVersion from cart item"
                );
            }
            else {
                Product p = pv.getProduct() ;
                if( p == null ) {
                    restResponse = RestResponse.ErrorInternal(
                        meta.setDataType("string"), 
                        "Error extraction Product from cart item"
                    );
                }
                else {
                    long newQuantity = item.getQuantity() + delta;
                    if( newQuantity < 0 ) {
                        restResponse = RestResponse.BadRequest(
                            meta.setDataType("string"), 
                            "'inc' causes negative quantity"
                        );
                    }
                    else if( newQuantity == 0 ) {
                        restResponse = RestResponse.BadRequest(
                            meta.setDataType("string"), 
                            "'inc' causes zero quantity. For deletion use DELETE request"
                        );
                    }
                    else if( newQuantity > pv.getStock() ) {
                        restResponse = RestResponse.BadRequest(
                            meta.setDataType("string"), 
                            "'inc' exceeded stock limit"
                        );
                    }
                    else {
                        isProcessOk = true;
                    }
                }
            }
        }
        
        if( isProcessOk ) {
            // вносимо зміни до cart_items
            // запустити перерахунок кошика (в середині ДАО)
            try { 
                cartDao.updateCartItem(item, delta);
                restResponse = RestResponse.Ok(
                    meta.setDataType("object"), 
                    getActiveCart(req)
                );
            }
            catch(SQLException ignored) {
                restResponse = RestResponse.ErrorInternal(
                    meta.setDataType("null"), 
                    null
                );
            }
        }
        resp.getWriter().print( gson.toJson( restResponse ) );
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Видалення працює в трьох режимах:
        // - видалення окремої позиції в кошику (drop item) | ciid = ...
        // - скасування кошику (drop cart) | status = 0
        // - придбання кошику (checkout)   | status = 1
        
        // перевіряємо який з параметрів присутній у запиті,
        // якщо немає жодного, то помилка
        RestResponse restResponse;
        String ciid = req.getParameter("ciid");
        restResponse =  ciid != null
        ? dropCartItem(req)
        : switch( req.getParameter("status") ) {
            case "0"  -> dropActiveCart();
            case "1"  -> checkoutActiveCart();
            case null -> RestResponse.QueryParamMissed(meta, "'ciid' or 'status' must be present");
            default   -> RestResponse.ParameterInvalid(meta, "'status' only 0 or 1");
        };
        
        resp.getWriter().print( gson.toJson(restResponse) );
    }
    
    private RestResponse dropCartItem(HttpServletRequest req) {
        String ciid = req.getParameter("ciid");
        meta.setServiceName( meta.getServiceName() + ": Drop Cart Item");
        try {
            return cartDao.deleteCartItem(userId, ciid)
                ? RestResponse.Ok(meta.setDataType("object"), getActiveCart(req))
                : RestResponse.Unprocessable(meta.setDataType("string"), "User has no open cart");
        }
        catch(SQLException ignored) {
            return RestResponse.ErrorInternal(meta.setDataType("null"), null);
        }
        /*
        Д.З. Реалізувати поглиблену перевірку при видаленні 
        CartItem:
        - переконатись, що він взагалі існує у БД (404)
        - переконатись, що даний CartItem належить авторизованому користувачеві (403)
        - переконатись, що користувач має відкритий кошик (422)
        - переконатись, що він належить до активного (відкритого) кошику (409)
        
        */
    }
   
    private RestResponse dropActiveCart() {
        meta.setServiceName( meta.getServiceName() + ": Drop Active Cart");
        return setCartStatus((byte)0);
    }
    
    private RestResponse checkoutActiveCart() {
        meta.setServiceName( meta.getServiceName() + ": Checkout Active Cart");
        return setCartStatus((byte)1);
    }
    
    private RestResponse setCartStatus(byte status) {
        try {
            return cartDao.updateCartStatus(userId, status)
                ? RestResponse.Ok(meta.setDataType("null"), null)
                : RestResponse.Unprocessable(meta.setDataType("string"), "User has no open cart");
        }
        catch(SQLException ignored) {
            return RestResponse.ErrorInternal(meta.setDataType("null"), null);
        }
    }
        
    private Cart getActiveCart(HttpServletRequest req) {
        Cart activeCart;
        try {
            activeCart = cartDao.getUserActiveCart(userId);
        }
        catch(SQLException ignored){ return null; }
        
        if( activeCart == null ) return null;
        
        String prefix = StorageServlet.getPathPrefix(req);
        for( CartItem ci : activeCart.getCartItems() ) {
            ProductVersion pv = ci.getProductVersion();
            String imgUrl = pv.getImageUrl();
            if( imgUrl != null) {
                pv.setImageUrl( prefix + imgUrl );
            }
            Product p = pv.getProduct();
            if( p != null ) {
                imgUrl = p.getImageUrl();
                if( imgUrl != null ) {
                    p.setImageUrl( prefix + imgUrl );
                }
            }            
        }
        return activeCart;
    }
}
/*
Д.З. Реалізувати точку /cart/ordered, яка буде повертати
історію, але лише придбаних (замовлених) кошиків.
Без видалених.
А також точку /cart/dropped, яка повертатиме скасовані замовлення.
*/