package step.learning.java231web.servlets;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;
import step.learning.java231web.data.dao.ProductDao;
import step.learning.java231web.data.dao.ProductSectionDao;
import step.learning.java231web.data.dao.ProductVersionDao;
import step.learning.java231web.data.dto.Product;
import step.learning.java231web.data.dto.ProductSection;
import step.learning.java231web.data.dto.ProductVersion;
import step.learning.java231web.data.models.AdminProductViewModel;
import step.learning.java231web.services.form.FormParseException;
import step.learning.java231web.services.form.IFormParseResult;
import step.learning.java231web.services.form.IFormParseService;
import step.learning.java231web.services.storage.IStorageService;

/**
 *
 * @author Lector
 */
@Singleton
public class AdminServlet extends HttpServlet {
    private final ProductSectionDao productSectionDao;
    private final ProductDao productDao;
    private final ProductVersionDao productVersionDao; 
    private final IStorageService storageService;
    private final IFormParseService formParseService;
    
    
    @Inject
    public AdminServlet(ProductVersionDao productVersionDao, ProductDao productDao, ProductSectionDao productSectionDao, step.learning.java231web.services.storage.IStorageService storageService, step.learning.java231web.services.form.IFormParseService formParseService) {
        this.productSectionDao = productSectionDao;
        this.productDao = productDao;
        this.productVersionDao = productVersionDao;
        this.storageService = storageService;
        this.formParseService = formParseService;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("servlet", "admin");   
        String pathInfo = req.getPathInfo();
        if(pathInfo == null || "/".equals(pathInfo)) {
            homeView(req, resp);
        }
        else if("/product".equals(pathInfo)) {
            productView(req, resp);
        }
        else if("/section".equals(pathInfo)) {
            sectionView(req, resp);
        }
        /*
        Д.З. Реалізувати сторінку 404 для внутрішніх маршрутів
        адміністративної сторінки.
        */
    }
    
    private void homeView(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("pathInfo", "home"); 
        String pathInfo = req.getPathInfo();
        (pathInfo == null 
                ? req.getRequestDispatcher("/index.jsp")
                : req.getRequestDispatcher("../index.jsp")
        ).forward(req, resp);
    }
    
    private void productView(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("pathInfo", "product"); 
        try {
            req.setAttribute("viewModel", 
                    new AdminProductViewModel()
                    .setProductSections( productSectionDao.getSections() )
                    .setProducts( productDao.getAllProducts() )
            );
        }
        catch(SQLException ignore) { }
        
        req.getRequestDispatcher("../index.jsp").forward(req, resp);
    }
    
    private void sectionView(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("pathInfo", "section"); 
        try {
            req.setAttribute("viewModel", 
                    new AdminProductViewModel()
                    .setProductSections(productSectionDao.getSections())
                    .setProducts( productDao.getAllProducts() )
            );
        }
        catch(SQLException ignore) { }
        
        req.getRequestDispatcher("../index.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("servlet", "admin");   
        String pathInfo = req.getPathInfo();
        if(null == pathInfo) {
            homeView(req, resp);
        }
        else switch (pathInfo) {
            case "/" -> homeView(req, resp);
            case "/product" -> processProductForm(req, resp);
            case "/product-version" -> processProductVersionForm(req, resp);
            case "/section" -> processSectionForm(req, resp);
            default -> {
            }
        }
    }
    
    private void processProductVersionForm(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
       IFormParseResult form;
       AdminProductViewModel viewModel = new AdminProductViewModel();
       try {
           viewModel
                .setProductSections(productSectionDao.getSections())
                .setProducts( productDao.getAllProducts() );
           
           form = formParseService.parse(req);
           /*
           Д.З. Реалізувати валідацію даних
           форми додавання нової версії товару
           з відображенням помилок на сторінці форми.
           */
            String filename = storageService.save(
                    form.getFiles().get("product-version-image")
            );
            Map<String,String> fields = form.getFields();
            ProductVersion productVersion = new ProductVersion()
                    .setTitleAddon(
                            fields.get("product-version-title"))
                    .setDescriptionAddon(
                            fields.get("product-version-description"))
                    .setSlugAddon(
                            fields.get("product-version-slug"))
                    .setOrderInPrice(
                            Long.parseLong(fields.get("product-version-order")))
                    .setPrice(
                            Double.parseDouble(fields.get("product-version-price")))
                    .setStock(
                            Long.parseLong(fields.get("product-version-stock")))
                    .setProductId(
                            UUID.fromString(fields.get("product-id")))
                    .setImageUrl(filename);
            UUID productVersionId = productVersionDao.addProductVersion(productVersion);
            viewModel.setOkMessage("New IDs: " + productVersionId);
       }
       catch(IOException | SQLException | FormParseException ex) {
           viewModel.setExceptionMessage(ex.getMessage());
       }
       req.setAttribute("viewModel", viewModel);
       req.setAttribute("pathInfo", "product");
       req.getRequestDispatcher("../index.jsp").forward(req, resp);
    }

    private void processProductForm(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
       IFormParseResult form;
       AdminProductViewModel viewModel = new AdminProductViewModel();
       try {
           viewModel
                .setProductSections(productSectionDao.getSections())
                .setProducts( productDao.getAllProducts() );
           form = formParseService.parse(req);
           /*
           Д.З. Реалізувати валідацію даних
           форми додавання нового товару
           з відображенням помилок на сторінці форми.
           */
            String filename = storageService.save(
                    form.getFiles().get("product-image")
            );
            Map<String,String> fields = form.getFields();
            Product product = new Product()
                   .setTitle(fields.get("product-title"))
                   .setDescription(fields.get("product-description"))
                   .setSectionId(UUID.fromString(fields.get("product-section-id")))
                   .setSlug(fields.get("product-slug"))
                   .setImageUrl(filename)
                   .setOrderInPrice(Long.parseLong(fields.get("product-order")));
            ProductVersion productVersion = new ProductVersion()
                    .setOrderInPrice(1)
                    .setPrice(Double.parseDouble(fields.get("product-price")))
                    .setStock(Long.parseLong(fields.get("product-stock")));
            UUID productId = productDao.addProduct(product);
            productVersion.setProductId(productId);
            UUID productVersionId = productVersionDao.addProductVersion(productVersion);
            viewModel.setOkMessage(
                    "New IDs: " + productId + ", " + productVersionId);
       }
       catch(IOException | SQLException | FormParseException ex) {
           viewModel.setExceptionMessage(ex.getMessage());
       }
       req.setAttribute("viewModel", viewModel);
       req.setAttribute("pathInfo", "product");
       req.getRequestDispatcher("../index.jsp").forward(req, resp);
    }

    private void processSectionForm(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
       IFormParseResult form;
       AdminProductViewModel viewModel = new AdminProductViewModel();
       try {
           viewModel
                .setProductSections(productSectionDao.getSections())
                .setProducts( productDao.getAllProducts() );
           form = formParseService.parse(req);
           /*
           Д.З. Реалізувати валідацію даних
           форми додавання нового розділу
           з відображенням помилок на сторінці форми.
           */
            String filename = storageService.save(
                    form.getFiles().get("section-image")
            );
            Map<String,String> fields = form.getFields();
            ProductSection section = new ProductSection()
                   .setTitle(fields.get("section-title"))
                   .setDescription(fields.get("section-description"))
                   .setSlug(fields.get("section-slug"))
                   .setImageUrl(filename)
                   .setOrderInPrice(Long.parseLong(fields.get("section-order")));
            String parentId = fields.get("section-parent-id");
            if(parentId != null && !"".equals(parentId)) {
                   section.setParentId( UUID.fromString(parentId) );
            }
            UUID sectionId = productSectionDao.addProductSection(section);
            viewModel.setOkMessage(
                    "New section ID: " + sectionId);
       }
       catch(IOException | SQLException | FormParseException ex) {
           viewModel.setExceptionMessage(ex.getMessage());
       }
       req.setAttribute("viewModel", viewModel);
       req.setAttribute("pathInfo", "section");
       req.getRequestDispatcher("../index.jsp").forward(req, resp);
    }

}
