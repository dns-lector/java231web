package step.learning.java231web.ioc;

import com.google.inject.servlet.ServletModule;
import step.learning.java231web.filters.*;
import step.learning.java231web.servlets.*;

/**
 * Модуль конфігурації сервлетів (і фільтрів) інжектора
 * @author Lector
 */
public class IocServletsModule extends ServletModule {

    @Override
    protected void configureServlets() {
        // З переходом на ІоС необхідно зняти всі @Web-анотації
        // з фільтрів та сервлетів, а також прибрати їх з web.xml
        // До фільтрів та сервлетів НЕОБХІДНО додати анотацію 
        // @Singleton
        filter("/*").through( EncodingFilter.class );
        filter("/*").through( CorsFilter.class     );
        filter("/*").through( AuthFilter.class     );
        
        serve("/"         ).with( HomeServlet.class    );
        serve("/about"    ).with( AboutServlet.class   );
        serve("/admin"    ).with( AdminServlet.class   );
        serve("/admin/*"  ).with( AdminServlet.class   );        
        serve("/cart"     ).with( CartServlet.class    );        
        serve("/cart/*"   ).with( CartServlet.class    );        
        serve("/db"       ).with( DbServlet.class      );
        serve("/gson"     ).with( GsonServlet.class    );
        serve("/product/*").with( ProductServlet.class );
        serve("/section"  ).with( ProductSectionServlet.class );
        serve("/section/*").with( ProductSectionServlet.class );
        serve("/user"     ).with( UserServlet.class    );
        serve("/user/*"   ).with( UserServlet.class    );
        
        // /storage/*
        serve("/" + StorageServlet.SERVLET_PATH + "/*")
                .with( StorageServlet.class );
    }
    
}
