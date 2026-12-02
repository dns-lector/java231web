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
import java.util.HashMap;
import java.util.Map;
import step.learning.java231web.data.dao.ProductDao;
import step.learning.java231web.data.dto.Product;
import step.learning.java231web.data.dto.ProductVersion;
import step.learning.java231web.rest.RestMeta;
import step.learning.java231web.rest.RestResponse;

/**
 * API endpoint for /product/{slug} url
 * @author Lector
 */
@Singleton
public class ProductServlet extends HttpServlet {
    private final ProductDao productDao;
    private final Gson gson;
    private final RestMeta meta = new RestMeta()
            .setServiceName( "API 'Products'" )
            .setManipulations( new String[]{ "GET" } )
            .setLinks( new HashMap<>( Map.ofEntries(
                    // Map.entry("list", "/"),
                    Map.entry("details", "/{slug}")
            )));

    @Inject
    public ProductServlet(ProductDao productDao, Gson gson) {
        this.productDao = productDao;
        this.gson = gson;
    }
    
    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        meta.setServerTime( System.currentTimeMillis() );
        super.service(req, resp);
    }    


    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String slug = req.getPathInfo().substring(1);
        RestResponse restResponse;
        meta.setParameters( Map.ofEntries( Map.entry("slug", slug) ));
        try {
            Product product = productDao.getProductBySlug(slug);
            if(product == null) {
                restResponse = RestResponse.NotFound(meta.setDataType("null"), null);
            }
            else {
                String prefix = StorageServlet.getPathPrefix(req);
                if( product.getImageUrl() != null ) {
                    product.setImageUrl( prefix + product.getImageUrl() );
                }
                for( ProductVersion pv : product.getVersions() ) {
                    if(pv.getImageUrl() == null) {
                        pv.setImageUrl( product.getImageUrl() );
                    }
                    else {
                        pv.setImageUrl( prefix + pv.getImageUrl() );
                    }
                }
                restResponse = RestResponse.Ok(
                        meta
                            .setCacheTime(1000000)
                            .setDataType("object"),
                        product
                );      
            }
        } 
        catch (SQLException ex) {
            restResponse = RestResponse.ErrorInternal(
                    meta.setDataType("null"), 
                    null
            );
        }
        resp.setContentType("application/json");
        resp.getWriter().print( gson.toJson(restResponse) );
    }
    
}
